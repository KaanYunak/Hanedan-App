$ErrorActionPreference = "Stop"
$projectRoot = Split-Path -Parent $PSScriptRoot
$sourceApp = Join-Path $projectRoot "dist\Hanedan"
$installRoot = Join-Path $env:LOCALAPPDATA "Programs\Hanedan"
$desktop = [Environment]::GetFolderPath("Desktop")

if (-not (Test-Path -LiteralPath (Join-Path $sourceApp "Hanedan.exe"))) {
    throw "Önce scripts\package-windows.ps1 çalıştırılmalıdır."
}

New-Item -ItemType Directory -Force -Path $installRoot | Out-Null
Copy-Item -Path (Join-Path $sourceApp "*") -Destination $installRoot -Recurse -Force

$shell = New-Object -ComObject WScript.Shell
$shortcut = $shell.CreateShortcut((Join-Path $desktop "Hanedan.lnk"))
$shortcut.TargetPath = Join-Path $installRoot "Hanedan.exe"
$shortcut.WorkingDirectory = $installRoot
$shortcut.IconLocation = Join-Path $installRoot "Hanedan.exe"
$shortcut.Description = "Hanedan aile kasası"
$shortcut.Save()

Write-Host "Hanedan kuruldu ve masaüstü kısayolu oluşturuldu." -ForegroundColor Green
