# -*- coding: utf-8 -*-
"""教室直播查看器（音画同源版）—— 换教室就能看实时直播，声音画面天然同步。

启动：
    .venv\\Scripts\\python.exe viewer.py
浏览器打开  http://127.0.0.1:8010

为什么音画能对齐：
    每路只起**一个** ffmpeg 进程，直接 `-c copy` 把 FLV 里的 h264+aac 重新封装成
    分片 MP4（fragmented MP4）推给浏览器 <video>。音视频在同一个容器、同一时间轴，
    由 mp4 封装器负责对齐；不再像之前那样"视频走 OpenCV、声音单独一路 ffmpeg"两条独立流。

代价：分片按关键帧切，起播有 1~2 秒容器延迟（换来音画同步 + 带宽从 JPEG 的 ~1.5MB/s
降到 H.264 的 ~300KB/s）。
"""
from __future__ import annotations

import sys
import json
import os
import threading
import logging
from logging.handlers import RotatingFileHandler
import time
from pathlib import Path
from typing import Any, Dict, List, Optional

from fastapi import FastAPI, HTTPException
from fastapi.responses import HTMLResponse, StreamingResponse

BASE_DIR = Path(sys.executable).resolve().parent if getattr(sys, 'frozen', False) else Path(__file__).resolve().parent
JSON_DIR = BASE_DIR if any(BASE_DIR.glob("w*.json")) else (BASE_DIR / "empyt_find")

HOST = os.environ.get("VIEW_HOST", "127.0.0.1")
PORT = int(os.environ.get("VIEW_PORT", "8010"))
MAX_STREAMS = 1  # Desktop always decodes exactly one camera at a time.

STREAM_ID_BASE = os.environ.get("STREAM_ID_BASE", "6101120000132000")
STREAM_URL_TEMPLATE = os.environ.get(
    "STREAM_URL_TEMPLATE",
    "https://nmedia.chd.edu.cn:32001/nmserv/59.74.136.77:32003/live/"
    + STREAM_ID_BASE + "{name:04d}/1599664/live.flv",
)

# 推流模式：encode = 重新编码（时间戳重生成，最稳，音画同源）；
#           copy   = 直接封装（CPU≈0，但源流时间戳异常时浏览器会解码失败）
ENC_MODE = os.environ.get("ENC_MODE", "encode")
ENC_HEIGHT = int(os.environ.get("ENC_HEIGHT", "720"))   # 输出画面高度（宽按比例）
ENC_CRF = int(os.environ.get("ENC_CRF", "26"))
ENC_GOP = int(os.environ.get("ENC_GOP", "25"))

FFMPEG: Optional[str] = None
try:
    import imageio_ffmpeg

    FFMPEG = imageio_ffmpeg.get_ffmpeg_exe()
except Exception:  # noqa: BLE001
    FFMPEG = None


def load_cameras(prefix: str) -> List[Dict[str, str]]:
    cams: List[Dict[str, str]] = []
    if not JSON_DIR.exists():
        return cams
    for jp in sorted(JSON_DIR.glob("w*.json")):
        try:
            data = json.loads(jp.read_text(encoding="utf-8"))
        except Exception:  # noqa: BLE001
            continue
        for item in data:
            text = str(item.get("text", ""))
            if not text.startswith(prefix):
                continue
            try:
                name = int(item.get("name"))
            except (TypeError, ValueError):
                continue
            cams.append({"text": text, "name": str(name),
                         "url": STREAM_URL_TEMPLATE.format(name=name)})
    return cams


def all_rooms() -> List[Dict[str, Any]]:
    rooms: Dict[str, List[str]] = {}
    for cam in load_cameras(""):
        rooms.setdefault(cam["text"], []).append(cam["name"])
    return [{"text": t, "cams": sorted(v, key=lambda s: int(s) if s.isdigit() else 0)}
            for t, v in sorted(rooms.items())]


class Manager:
    """Each browser session owns its selection; tabs cannot replace each other's streams."""
    def __init__(self):
        self.lock = threading.Lock()
        self.sessions = {}

    def select(self, text, sid=""):
        # Exact room matching also prevents prefix collisions.
        cams = [c for c in load_cameras(text) if c["text"] == text] if text else []
        with self.lock:
            self.sessions[sid] = {"text": text or None, "cams": cams, "seen": time.monotonic()}
            for key, value in list(self.sessions.items()):
                if key != sid and time.monotonic() - value["seen"] > 3600:
                    self.sessions.pop(key, None)

    def state(self, sid=""):
        with self.lock:
            value = self.sessions.get(sid, {"text": None, "cams": []})
            value["seen"] = time.monotonic()
            return {"text": value["text"],
                    "cams": [{"text": c["text"], "name": c["name"]} for c in value["cams"]],
                    "max_streams": MAX_STREAMS}

    def url_of(self, text, name, sid=""):
        with self.lock:
            for c in self.sessions.get(sid, {}).get("cams", []):
                if c["text"] == text and c["name"] == name:
                    return c["url"]
        return None


manager = Manager()
app = FastAPI(title="教室直播查看器")
stream_log = logging.getLogger("classroom.stream")
stream_log.setLevel(logging.INFO)
if not stream_log.handlers:
    handler = RotatingFileHandler(BASE_DIR / "viewer_stream.log", maxBytes=2_000_000, backupCount=2, encoding="utf-8")
    handler.setFormatter(logging.Formatter("%(asctime)s %(levelname)s %(message)s"))
    stream_log.addHandler(handler)

def _drain_errors(proc, camera):
    for line in iter(proc.stderr.readline, b""):
        stream_log.warning("camera=%s ffmpeg=%s", camera, line.decode("utf-8", errors="replace").strip())
    proc.stderr.close()

# 并发按"活着的 ffmpeg 进程"计数。浏览器断开时同步生成器可能收不到取消信号，
# 单靠 finally 会漏进程，因此用前端心跳回收：页面周期性上报仍需要的路数，
# 心跳里消失的、或超过 IDLE_TIMEOUT 秒没有任何心跳的进程一律杀掉。
_procs: Dict[int, Dict[str, Any]] = {}
_procs_lock = threading.RLock()
IDLE_TIMEOUT = float(os.environ.get("IDLE_TIMEOUT", "90"))


def _live_count() -> int:
    with _procs_lock:
        for pid, rec in list(_procs.items()):
            if rec["proc"].poll() is not None:
                _procs.pop(pid, None)
        return len(_procs)


def _register(proc: Any, sid: str, cam: str) -> None:
    with _procs_lock:
        _procs[id(proc)] = {"proc": proc, "sid": sid, "cam": cam, "seen": time.time()}


def _unregister(proc: Any) -> None:
    with _procs_lock:
        _procs.pop(id(proc), None)


def _kill_same(sid: str, cam: str) -> int:
    """同一会话同一路重连时，先把旧的 ffmpeg 杀掉，避免同一路堆多个进程。"""
    killed = 0
    with _procs_lock:
        for pid, rec in list(_procs.items()):
            if rec["sid"] == sid and rec["cam"] == cam:
                try:
                    rec["proc"].kill()
                except Exception:  # noqa: BLE001
                    pass
                _procs.pop(pid, None)
                killed += 1
    return killed


def _keep(sid: str, cams: List[str]) -> Dict[str, int]:
    """更新心跳，并杀掉该会话中不再需要的流。"""
    now = time.time()
    killed = 0
    with _procs_lock:
        for pid, rec in list(_procs.items()):
            if rec["sid"] != sid:
                continue
            if rec["cam"] in cams:
                rec["seen"] = now
            else:
                stream_log.info("heartbeat release session=%s camera=%s", sid, rec["cam"])
                try:
                    rec["proc"].kill()
                except Exception:  # noqa: BLE001
                    pass
                _procs.pop(pid, None)
                killed += 1
        alive = sum(1 for r in _procs.values() if r["proc"].poll() is None)
    return {"killed": killed, "alive": alive}


def _reaper() -> None:
    while True:
        now = time.time()
        with _procs_lock:
            for pid, rec in list(_procs.items()):
                if rec["proc"].poll() is not None or now - rec["seen"] > IDLE_TIMEOUT:
                    stream_log.info("reap session=%s camera=%s idle=%.1fs code=%s", rec["sid"], rec["cam"], now-rec["seen"], rec["proc"].poll())
                    try:
                        rec["proc"].kill()
                    except Exception:  # noqa: BLE001
                        pass
                    _procs.pop(pid, None)
        time.sleep(3)


def _start_stream(cmd, sid, camera):
    """Replace the sole decoder atomically, and wait for it to exit before starting another."""
    import subprocess
    with _procs_lock:
        for record in list(_procs.values()):
            old = record["proc"]
            if old.poll() is None:
                old.kill()
            old.wait(timeout=5)
        _procs.clear()
        proc = subprocess.Popen(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE, bufsize=0,
                                creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
        try:
            if callable(globals().get("STREAM_PROCESS_STARTED")):
                STREAM_PROCESS_STARTED(proc)
            _register(proc, sid, camera)
        except Exception:
            proc.kill()
            proc.wait(timeout=5)
            raise
        return proc


@app.get("/api/rooms")
def api_rooms() -> Dict[str, Any]:
    rooms = all_rooms()
    return {"total": len(rooms), "rooms": rooms}


@app.get("/api/select")
def api_select(text: str = "", s: str = "") -> Dict[str, Any]:
    text = text.strip()
    if text and not any(r["text"] == text for r in all_rooms()):
        raise HTTPException(404, "教室不存在")
    manager.select(text, s)
    return manager.state(s)


@app.get("/api/keep")
def api_keep(s: str = "", cams: str = "") -> Dict[str, Any]:
    wanted = [c for c in cams.split(",") if c]
    return _keep(s, wanted)


@app.get("/api/state")
def api_state(s: str = "") -> Dict[str, Any]:
    return manager.state(s)


@app.get("/av/{text}/{name}")
def av(text: str, name: str, s: str = "", quality: str = "smooth") -> StreamingResponse:
    """单进程 FFmpeg：抽 FLV 的 h264+aac → 分片 MP4，音画同容器同时间轴。"""
    url = manager.url_of(text, name, s)
    if url is None:
        raise HTTPException(404, "camera not selected")
    if not FFMPEG:
        raise HTTPException(503, "ffmpeg 不可用，请先 pip install imageio-ffmpeg")
    if quality not in ("smooth", "standard"):
        raise HTTPException(400, "不支持的画质")
    height, fps, crf = (540, 20, 28) if quality == "smooth" else (ENC_HEIGHT, 25, ENC_CRF)
    _kill_same(s, f"{text}/{name}")

    def gen():
        import subprocess

        if ENC_MODE == "copy":
            vcodec = ["-c", "copy"]
        else:
            vcodec = ["-vf", f"fps={fps},scale=-2:{height}",
                      "-c:v", "libx264", "-preset", "ultrafast", "-tune", "zerolatency",
                      "-g", str(fps), "-crf", str(crf),
                      "-maxrate", "1400k" if quality == "smooth" else "2800k", "-bufsize", "1400k" if quality == "smooth" else "2800k",
                      "-pix_fmt", "yuv420p", "-r", str(fps), "-fps_mode", "cfr", "-c:a", "aac", "-b:a", "96k", "-ar", "48000"]
        cmd = [str(FFMPEG), "-hide_banner", "-loglevel", "error",
               "-fflags", "nobuffer", "-flags", "low_delay",
               "-reconnect", "1", "-reconnect_streamed", "1", "-reconnect_delay_max", "5",
               "-probesize", "262144", "-analyzeduration", "500000",
               "-rw_timeout", "15000000", "-i", url,
               *vcodec,
               "-f", "mp4",
               "-movflags", "frag_keyframe+empty_moov+default_base_moof",
               "-flush_packets", "1", "-frag_duration", "200000",       # 0.2s 一片，压低起播延迟
               "pipe:1"]
        proc = _start_stream(cmd, s, f"{text}/{name}")
        stream_log.info("start session=%s camera=%s/%s pid=%s", s, text, name, proc.pid)
        threading.Thread(target=_drain_errors, args=(proc, f"{text}/{name}"), daemon=True).start()
        try:
            while True:
                chunk = proc.stdout.read(65536)
                if not chunk:
                    break
                yield chunk
        finally:
            try:
                proc.kill()
            except Exception:  # noqa: BLE001
                pass
            try:
                proc.wait(timeout=3)
            except Exception:
                pass
            stream_log.info("stop session=%s camera=%s/%s code=%s", s, text, name, proc.poll())
            _unregister(proc)

    return StreamingResponse(gen(), media_type="video/mp4",
                             headers={"Cache-Control": "no-store", "Accept-Ranges": "none"})


@app.get("/mjpeg/{text}/{name}")
def mjpeg(text: str, name: str, s: str = "") -> StreamingResponse:
    """兜底：浏览器播不了 mp4 时用 MJPEG（无声音）。"""
    url = manager.url_of(text, name, s)
    if url is None:
        raise HTTPException(404, "camera not selected")
    if not FFMPEG:
        raise HTTPException(503, "ffmpeg 不可用")

    def gen():
        import subprocess

        cmd = [str(FFMPEG), "-hide_banner", "-loglevel", "error",
               "-rw_timeout", "15000000", "-i", url, "-an", "-vf", "scale=720:-2", "-q:v", "6",
               "-f", "mpjpeg", "-boundary_tag", "frame", "pipe:1"]
        proc = _start_stream(cmd, s, f"{text}/{name}")
        stream_log.info("start session=%s camera=%s/%s pid=%s", s, text, name, proc.pid)
        threading.Thread(target=_drain_errors, args=(proc, f"{text}/{name}"), daemon=True).start()
        try:
            while True:
                chunk = proc.stdout.read(65536)
                if not chunk:
                    break
                yield chunk
        finally:
            try:
                proc.kill()
            except Exception:  # noqa: BLE001
                pass
            try:
                proc.wait(timeout=3)
            except Exception:
                pass
            stream_log.info("stop session=%s camera=%s/%s code=%s", s, text, name, proc.poll())
            _unregister(proc)

    return StreamingResponse(gen(), media_type="multipart/x-mixed-replace; boundary=frame",
                             headers={"Cache-Control": "no-store"})


PAGE = (BASE_DIR / "viewer.html").read_text(encoding="utf-8")
@app.get("/", response_class=HTMLResponse)
def index() -> str:
    return PAGE


def _port_in_use() -> bool:
    import socket

    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as s:
        s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        try:
            s.bind((HOST, PORT))
        except OSError:
            return True
    return False


def main() -> None:
    import uvicorn

    if _port_in_use():          # 单实例：端口已被占用就不再起第二个服务
        print(f"端口 {PORT} 已被占用，查看器已在运行： http://{HOST}:{PORT}")
        return

    print(f"教室 JSON 目录：{JSON_DIR}")
    print(f"教室总数 {len(all_rooms())}；并发上限 {MAX_STREAMS} 路")
    print(f"推流模式 {ENC_MODE}（高度 {ENC_HEIGHT}px, crf {ENC_CRF}, gop {ENC_GOP}）；ffmpeg={FFMPEG}")
    threading.Thread(target=_reaper, daemon=True).start()
    print(f"打开浏览器访问： http://{HOST}:{PORT}")
    uvicorn.run(app, host=HOST, port=PORT, log_level="warning")


if __name__ == "__main__":
    main()
