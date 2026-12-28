"""CHDview: one native window owns its HTTP server and all stream processes."""
from __future__ import annotations
import ctypes
from ctypes import wintypes
import logging
import os
from pathlib import Path
import socket
import sys
import threading
import time
import urllib.request

BASE = Path(sys.executable).resolve().parent if getattr(sys, 'frozen', False) else Path(__file__).resolve().parent
PORT = 18010
TITLE = 'CHDview'


class StreamJob:
    """Windows closes the job on crashes as well, terminating only our decoders."""
    def __init__(self):
        k = self.k = ctypes.WinDLL('kernel32', use_last_error=True)
        k.CreateJobObjectW.argtypes = [ctypes.c_void_p, wintypes.LPCWSTR]
        k.CreateJobObjectW.restype = wintypes.HANDLE
        k.SetInformationJobObject.argtypes = [wintypes.HANDLE, ctypes.c_int, ctypes.c_void_p, wintypes.DWORD]
        k.AssignProcessToJobObject.argtypes = [wintypes.HANDLE, wintypes.HANDLE]
        k.CloseHandle.argtypes = [wintypes.HANDLE]
        class Basic(ctypes.Structure):
            _fields_ = [('process_time', ctypes.c_longlong), ('job_time', ctypes.c_longlong),
                        ('flags', wintypes.DWORD), ('minimum', ctypes.c_size_t), ('maximum', ctypes.c_size_t),
                        ('active', wintypes.DWORD), ('affinity', ctypes.c_size_t),
                        ('priority', wintypes.DWORD), ('scheduling', wintypes.DWORD)]
        class IO(ctypes.Structure):
            _fields_ = [(name, ctypes.c_ulonglong) for name in ['read_ops','write_ops','other_ops','read_bytes','write_bytes','other_bytes']]
        class Extended(ctypes.Structure):
            _fields_ = [('basic', Basic), ('io', IO), ('process_memory', ctypes.c_size_t),
                        ('job_memory', ctypes.c_size_t), ('peak_process', ctypes.c_size_t), ('peak_job', ctypes.c_size_t)]
        self.handle = k.CreateJobObjectW(None, None)
        info = Extended(); info.basic.flags = 0x2000  # JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE
        if not self.handle or not k.SetInformationJobObject(self.handle, 9, ctypes.byref(info), ctypes.sizeof(info)):
            raise ctypes.WinError(ctypes.get_last_error())

    def assign(self, proc):
        if not self.k.AssignProcessToJobObject(self.handle, wintypes.HANDLE(int(proc._handle))):
            proc.kill()
            raise ctypes.WinError(ctypes.get_last_error())

    def close(self):
        if self.handle:
            self.k.CloseHandle(self.handle); self.handle = None


def main():
    # Binding a private fixed port also prevents simultaneous copies racing startup.
    sock = socket.socket()
    try:
        sock.bind(('127.0.0.1', PORT)); sock.listen(128)
    except OSError:
        sock.close()
        user = ctypes.windll.user32
        user.FindWindowW.argtypes = [wintypes.LPCWSTR, wintypes.LPCWSTR]
        user.FindWindowW.restype = wintypes.HWND
        hwnd = user.FindWindowW(None, TITLE)
        if hwnd:
            user.ShowWindow(hwnd, 9); user.SetForegroundWindow(hwnd)
        else:
            user.MessageBoxW(None, 'CHDview 正在启动，或端口 18010 已被占用。请稍后重试。', TITLE, 0x40)
        return
    import viewer
    import uvicorn
    import webview
    job = StreamJob()
    viewer.STREAM_PROCESS_STARTED = job.assign
    server = uvicorn.Server(uvicorn.Config(viewer.app, host='127.0.0.1', port=PORT,
                            log_level='warning', log_config=None, timeout_graceful_shutdown=2))
    thread = threading.Thread(target=lambda: server.run(sockets=[sock]), daemon=True)
    stopped = threading.Event()

    cleanup_lock = threading.Lock()

    def stop_once():
        if stopped.is_set(): return
        stopped.set()
        job.close()  # Includes decoders that have not yet registered with viewer.
        server.should_exit = True
        thread.join(timeout=5)
        sock.close()

    def stop():
        with cleanup_lock:
            stop_once()

    try:
        thread.start()
        threading.Thread(target=viewer._reaper, daemon=True).start()
        deadline = time.monotonic() + 20
        while not server.started:
            if not thread.is_alive() or time.monotonic() > deadline:
                raise RuntimeError('本地播放服务启动失败，请查看 desktop.log')
            time.sleep(.1)
        window = webview.create_window(TITLE, f'http://127.0.0.1:{PORT}/', width=1280, height=820,
                                       min_size=(860, 560), background_color='#0f1116')
        window.events.closed += stop
        if '--self-test' in sys.argv:
            def smoke_test():
                import json
                result = None
                try:
                    for _ in range(35):
                        time.sleep(1)
                        result = json.loads(window.evaluate_js("JSON.stringify({rooms:typeof ROOMS==='undefined'?0:ROOMS.length,videos:document.querySelectorAll('video').length,width:document.querySelector('video')?.videoWidth||0,frames:document.querySelector('video')?.getVideoPlaybackQuality().totalVideoFrames||0})"))
                        if result['frames'] > 20:
                            break
                    (BASE / 'self-test.json').write_text(json.dumps(result), encoding='utf-8')
                finally:
                    window.destroy()
            window.events.loaded += smoke_test
        # Stable origin and profile preserve favorites and preferences across launches.
        webview.start(gui='edgechromium', debug=False, private_mode=False,
                      storage_path=str(BASE / 'desktop-profile'), icon=str(BASE / 'app.ico'))
    finally:
        stop()


if __name__ == '__main__':
    os.chdir(BASE)
    logging.basicConfig(filename=BASE / 'desktop.log', level=logging.INFO, encoding='utf-8',
                        format='%(asctime)s %(levelname)s %(message)s')
    # pythonw has no console streams; third-party libraries may still write to them.
    with open(BASE / 'desktop.log', 'a', encoding='utf-8') as output:
        sys.stdout = sys.stderr = output
        try:
            main()
        except Exception:
            logging.exception('CHDview desktop failed')
            ctypes.windll.user32.MessageBoxW(None, '启动失败，请查看目录内 desktop.log。', TITLE, 0x10)
