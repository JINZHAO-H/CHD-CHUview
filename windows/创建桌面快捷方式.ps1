$ErrorActionPreference = 'Stop'
$exe = Join-Path $PSScriptRoot 'CHDview.exe'
if (!(Test-Path -LiteralPath $exe)) { throw '请先解压整个文件夹' }
$desktop = [Environment]::GetFolderPath('Desktop')
$sc = (New-Object -ComObject WScript.Shell).CreateShortcut((Join-Path $desktop 'CHDview.lnk'))
$sc.TargetPath = $exe
$sc.WorkingDirectory = $PSScriptRoot
$sc.IconLocation = "$exe,0"
$sc.Description = 'CHDview 教室直播，关闭窗口自动退出'
$sc.Save()
Write-Host '已创建桌面 CHDview 快捷方式'
