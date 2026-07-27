param(
    [Parameter(ValueFromRemainingArguments = $true)]
    [string[]]$MavenArgs
)

$ErrorActionPreference = "Stop"
$version = "3.9.11"
$projectRoot = Split-Path -Parent (Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path))
$cacheRoot = Join-Path $env:USERPROFILE ".m2\wrapper\dists\apache-maven-$version"
$mavenHome = Join-Path $cacheRoot "apache-maven-$version"
$mavenCommand = Join-Path $mavenHome "bin\mvn.cmd"

if (-not (Test-Path -LiteralPath $mavenCommand)) {
    New-Item -ItemType Directory -Force -Path $cacheRoot | Out-Null
    $archive = Join-Path $cacheRoot "apache-maven-$version-bin.zip"
    $url = "https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/$version/apache-maven-$version-bin.zip"
    Write-Host "Hanedan build aracı indiriliyor: Apache Maven $version"
    Invoke-WebRequest -Uri $url -OutFile $archive -UseBasicParsing
    Expand-Archive -LiteralPath $archive -DestinationPath $cacheRoot -Force
    Remove-Item -LiteralPath $archive -Force
}

Push-Location $projectRoot
try {
    & $mavenCommand @MavenArgs
    exit $LASTEXITCODE
} finally {
    Pop-Location
}
