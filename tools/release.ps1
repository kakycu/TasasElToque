param(
    [Parameter(Mandatory = $true)]
    [ValidatePattern('^\d+\.\d+\.\d+$')]
    [string]$Version,

    [string]$Notes = ""
)

$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

if (git status --porcelain) {
    throw "Hay cambios sin confirmar. Haz commit o stash antes de publicar."
}

$currentBranch = git rev-parse --abbrev-ref HEAD
if ($currentBranch -ne "main") {
    throw "Debes estar en la rama main para publicar (rama actual: $currentBranch)."
}

$manifestPath = Join-Path $root "version.json"
$manifest = Get-Content $manifestPath -Raw | ConvertFrom-Json
$manifest.version = $Version
if ($Notes) {
    $manifest.notes = $Notes
}

$json = $manifest | ConvertTo-Json -Depth 5
[System.IO.File]::WriteAllText(
    $manifestPath,
    $json + "`n",
    [System.Text.UTF8Encoding]::new($false)
)

git add version.json
git commit -m "chore: preparar versión v$Version"
git tag "v$Version"
git push origin main
git push origin "v$Version"

Write-Host ""
Write-Host "Etiqueta v$Version enviada. GitHub Actions compilará el APK y publicará la release." -ForegroundColor Green
