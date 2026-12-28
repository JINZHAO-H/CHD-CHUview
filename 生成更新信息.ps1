param(
    [Parameter(Mandatory=$true)][string]$DownloadUrl,
    [string]$Notes = '修复问题并改善体验',
    [string]$Apk = "$PSScriptRoot\app\build\outputs\apk\debug\app-debug.apk"
)
$ErrorActionPreference='Stop'
if(-not $DownloadUrl.StartsWith('https://')){throw '下载地址必须使用 HTTPS'}
$apkFile=Get-Item -LiteralPath $Apk
$metadata=Get-Content -Raw -LiteralPath (Join-Path $apkFile.DirectoryName 'output-metadata.json') | ConvertFrom-Json
$entry=$metadata.elements | Where-Object { $_.outputFile -eq $apkFile.Name } | Select-Object -First 1
if(-not $entry){throw '未找到 APK 的版本元数据，请先完成构建'}
$feed=[ordered]@{
    versionCode=[int]$entry.versionCode
    versionName=[string]$entry.versionName
    minSdk=23
    notes=$Notes
    downloadUrl=$DownloadUrl
    sha256=(Get-FileHash -LiteralPath $apkFile.FullName -Algorithm SHA256).Hash.ToLowerInvariant()
}
$json=$feed | ConvertTo-Json
[System.IO.File]::WriteAllText((Join-Path $PSScriptRoot 'update.json'),$json,(New-Object System.Text.UTF8Encoding($false)))
Write-Output '已生成 update.json，请上传到 Gitee 仓库根目录。'
