# CHDview

长安大学教室直播客户端，包含 Android 原生应用与 Windows 桌面端。支持教室搜索、机位切换、收藏、全屏观看和声音控制；安卓端支持昼夜主题及平板布局。

## 下载与使用

前往 [Releases](https://github.com/JINZHAO-H/CHD-CHUview/releases) 下载：

- Android：`CHDview-v1.2.0.apk`，支持 Android 6.0 及以上系统。
- Windows：`CHDview-Windows-x64-portable.zip`，完整解压后运行 `CHDview.exe`。支持 Windows 10/11 64 位，需要 Microsoft Edge WebView2 运行时。

观看需要能够访问学校直播服务器的校园网络或合适的 VPN。选择教室后可切换机位；摄像头是否在线取决于直播源。

Windows 便携版需要保留完整文件夹，不能只复制 EXE。收藏和设置保存在解压目录的 `desktop-profile` 中。

## Android v1.2.0

采用黑白通透玻璃界面、珍珠灰日间主题与炭黑夜间主题，保留昼夜模式记忆、平板布局、全屏快捷栏、画面缩放和教室编号归并修复。

| 日间 | 夜间 |
| --- | --- |
| ![日间界面](docs/实际界面渲染-日间.png) | ![夜间界面](docs/实际界面渲染-夜间.png) |

完整说明见 [v1.2.0 更新内容](docs/v1.2.0更新内容.txt)。Android 版本号为 `1.2.0`，内部版本号为 `14`，包名为 `cn.classroom.live`。Windows 便携版作为独立桌面构建提供，不使用安卓版本号。

## 源码与构建

仓库根目录为 Android 工程，Windows 源码位于 `windows/`。

Android 需要 JDK 17、Android SDK Platform 35 和 Build Tools 34.0.0。使用 Android Studio 打开仓库根目录，或运行：

```powershell
.\gradlew.bat assembleDebug
```

APK 输出到 `app/build/outputs/apk/debug/`。GitHub Actions 的 `Build Android APK` 工作流也可生成调试 APK。

Windows 源码可在 Windows 系统安装 Python 后运行：

```powershell
cd windows
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe desktop_app.py
```

## 应用内更新

本次上传的 Android APK 与现有发行文件保持一致，应用内更新仍检查原 Gitee 仓库。这里只提供 GitHub 下载镜像；上传到 GitHub 不会自动改变已安装应用的更新来源。

根目录 `update.json` 已使用本仓库的 APK 下载链接。若以后迁移应用内更新，需要同时修改 `UpdateController.java` 中的仓库及更新接口地址，并使用原签名构建新 APK。

## 文件校验与许可

发行附件的 SHA-256 见 [SHA256SUMS.txt](SHA256SUMS.txt)。安卓工程附带 [Apache 2.0 许可文本](LICENSE-Apache-2.0.txt)；第三方组件遵循各自许可，Windows 便携包内保留第三方许可资料。
