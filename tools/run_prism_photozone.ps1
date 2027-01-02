<#
.SYNOPSIS
Deploy freshly built Nine Lives jar to Prism Launcher's "Vulkan Optimization" ("vulkan")
instance, run the automated Day + Night 3D Badge Photo Zone, and assemble zoomed contact sheets.
#>
param(
    [string]$PrismExe = "E:\Game\prism\prismlauncher.exe",
    [string]$InstanceDir = "E:\Game\prism\instances\Vulkan Optimization",
    [string]$InstanceId = "Vulkan Optimization",
    [int]$TimeoutSec = 240
)

$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path -Parent $PSScriptRoot
$ModVersion = ((Get-Content (Join-Path $RepoRoot "gradle.properties")) | Where-Object { $_ -match '^mod_version=' } | Select-Object -First 1) -replace '^mod_version=', ''
$JarSrc = Join-Path $RepoRoot "build\libs\ninelives-$ModVersion+mc26.3.jar"
$McDir = Join-Path $InstanceDir "minecraft"
$ModsDir = Join-Path $McDir "mods"
$ShotsDir = Join-Path $McDir "screenshots"
$PhotoSave = Join-Path $McDir "saves\nlphotozone"
$TriggerFile = Join-Path $McDir "ninelives_photozone.trigger"

if (!(Test-Path $JarSrc)) {
    throw "Mod JAR not found: $JarSrc. Run .\gradlew.bat build first."
}
if (!(Test-Path $PrismExe)) {
    throw "Prism Launcher not found: $PrismExe"
}
if (!(Test-Path $ModsDir)) {
    throw "Prism instance mods folder not found: $ModsDir"
}

$running = Get-Process javaw -ErrorAction SilentlyContinue | Where-Object { $_.Path -like "E:\Game\prism\*" }
if ($running) {
    throw "A Prism Launcher Minecraft process (PID $($running.Id -join ',')) is already running. Close it first so the JAR can be replaced safely."
}

Write-Host "[PhotoZone] Deploying $JarSrc -> $ModsDir"
Get-ChildItem $ModsDir -Filter "ninelives-*.jar" -ErrorAction SilentlyContinue | Remove-Item -Force
Copy-Item -Force $JarSrc (Join-Path $ModsDir (Split-Path $JarSrc -Leaf))

# Remove previous studio temp world & old photozone captures (never touches user saves)
if (Test-Path $PhotoSave) {
    Remove-Item -Recurse -Force $PhotoSave
}
Remove-Item -Path (Join-Path $ShotsDir "nl_photo_*.png") -ErrorAction SilentlyContinue

# Create one-shot trigger file (deleted automatically on mod init)
Set-Content -Path $TriggerFile -Value "photozone" -NoNewline

Write-Host "[PhotoZone] Launching Prism instance '$InstanceId' (offline mode)..."
Start-Process -FilePath $PrismExe -ArgumentList "-l `"$InstanceId`" -o reystin"

# Wait for javaw to spawn, then wait for it to finish cleanly
$deadline = (Get-Date).AddSeconds($TimeoutSec)
$mcProc = $null
while ((Get-Date) -lt $deadline) {
    $mcProc = Get-Process javaw -ErrorAction SilentlyContinue | Where-Object { $_.Path -like "E:\Game\prism\*" } | Select-Object -First 1
    if ($mcProc) { break }
    Start-Sleep -Seconds 2
}
if (-not $mcProc) {
    Remove-Item -Force $TriggerFile -ErrorAction SilentlyContinue
    throw "Timed out waiting for Prism Minecraft (javaw) to start."
}

Write-Host "[PhotoZone] Minecraft started (PID $($mcProc.Id)); waiting for Day + Night captures..."
while (-not $mcProc.HasExited) {
    if ((Get-Date) -ge $deadline) {
        throw "Timed out after ${TimeoutSec}s waiting for PhotoZone to finish."
    }
    Start-Sleep -Seconds 2
    $mcProc.Refresh()
}

# Clean up temporary studio world so user's saves list stays tidy
if (Test-Path $PhotoSave) {
    Remove-Item -Recurse -Force $PhotoSave -ErrorAction SilentlyContinue
}

$captured = Get-ChildItem -Path $ShotsDir -Filter "nl_photo_*.png" -ErrorAction SilentlyContinue | Sort-Object Name
Write-Host "[PhotoZone] Captured $($captured.Count) screenshots in $ShotsDir"
if ($captured.Count -eq 0) {
    throw "No nl_photo_*.png screenshots were created. Inspect $McDir\logs\latest.log."
}

# Assemble Day vs Night 3x zoomed contact sheets in build/
python -B (Join-Path $PSScriptRoot "make_photozone_sheets.py") $ShotsDir (Join-Path $RepoRoot "build")
