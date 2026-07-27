param(
    [ValidateSet("app-image", "exe")]
    [string]$Type = "app-image"
)

$ErrorActionPreference = "Stop"
$projectRoot = Split-Path -Parent $PSScriptRoot
$distDir = Join-Path $projectRoot "dist"
$appOutput = Join-Path $distDir "Hanedan"
$inputDir = Join-Path $projectRoot "target\app"
$jarPath = Join-Path $projectRoot "target\hanedan-app.jar"

Push-Location $projectRoot
try {
    $runningHanedan = Get-Process -Name "Hanedan" -ErrorAction SilentlyContinue
    if ($runningHanedan) {
        throw "Paketleme öncesinde açık Hanedan uygulamasını kapatın. Çalışan süreç varken Windows başlatıcısı güvenilir üretilemiyor."
    }

    & ".\mvnw.cmd" clean package
    if ($LASTEXITCODE -ne 0) { throw "Maven derlemesi başarısız oldu." }

    New-Item -ItemType Directory -Force -Path $inputDir | Out-Null
    Copy-Item -LiteralPath $jarPath -Destination (Join-Path $inputDir "hanedan-app.jar") -Force
    New-Item -ItemType Directory -Force -Path $distDir | Out-Null
    if (Test-Path -LiteralPath $appOutput) {
        $resolvedOutput = (Resolve-Path -LiteralPath $appOutput).Path
        $resolvedProject = (Resolve-Path -LiteralPath $projectRoot).Path
        if (-not $resolvedOutput.StartsWith($resolvedProject, [StringComparison]::OrdinalIgnoreCase)) {
            throw "Paket çıktı yolu proje dışında; işlem durduruldu."
        }
        Remove-Item -LiteralPath $resolvedOutput -Recurse -Force
    }

    $arguments = @(
        "--type", $Type,
        "--name", "Hanedan",
        "--dest", $distDir,
        "--input", $inputDir,
        "--main-jar", "hanedan-app.jar",
        "--main-class", "com.hanedan.app.Launcher",
        "--icon", (Join-Path $projectRoot "packaging\hanedan-vault.ico"),
        "--app-version", "1.0.0",
        "--vendor", "Hanedan",
        "--description", "Aile nakit havuzu ve varlık analizi",
        "--java-options", "-Dfile.encoding=UTF-8",
        "--add-modules", "ALL-MODULE-PATH"
    )

    if ($Type -eq "exe") {
        $arguments += @("--win-menu", "--win-shortcut", "--win-dir-chooser")
    }

    & jpackage @arguments
    if ($LASTEXITCODE -ne 0) { throw "jpackage işlemi başarısız oldu." }
    Write-Host "Hanedan paketi hazır: $distDir" -ForegroundColor Green
} finally {
    Pop-Location
}
