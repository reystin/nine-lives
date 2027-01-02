param(
    [string]$PrismExe = "E:\Game\prism\prismlauncher.exe",
    [string]$InstanceDir = "E:\Game\prism\instances\Vulkan Optimization",
    [string]$InstanceId = "Vulkan Optimization",
    [string]$OfflineName = "reystin",
    [int]$TimeoutSeconds = 240
)

$ErrorActionPreference = "Stop"
$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$ModVersion = ((Get-Content (Join-Path $RepoRoot "gradle.properties")) | Where-Object { $_ -match '^mod_version=' } | Select-Object -First 1) -replace '^mod_version=', ''
$JarPath = Join-Path $RepoRoot "build\libs\ninelives-$ModVersion+mc26.3.jar"
$McDir = Join-Path $InstanceDir "minecraft"
$ModsDir = Join-Path $McDir "mods"
$ShotsDir = Join-Path $McDir "screenshots"
$TempSave = Join-Path $McDir "saves\nlmediashow"
$TriggerFile = Join-Path $McDir "ninelives_mediashow.trigger"

if (-not (Test-Path $JarPath)) {
    throw "Built jar not found: $JarPath. Run .\gradlew.bat build first."
}
if (-not (Test-Path $PrismExe)) {
    throw "Prism Launcher not found: $PrismExe"
}

Write-Host "[MediaShow] Deploying $JarPath -> $ModsDir"
Get-ChildItem $ModsDir -Filter "ninelives-*.jar" -ErrorAction SilentlyContinue | Remove-Item -Force
Copy-Item $JarPath (Join-Path $ModsDir (Split-Path $JarPath -Leaf)) -Force

# Clean only temporary mediashow world and previous mediashow frames (never touch user's saves).
if (Test-Path $TempSave) { Remove-Item $TempSave -Recurse -Force }
Get-ChildItem $ShotsDir -Filter "nl_media_*.png" -ErrorAction SilentlyContinue | Remove-Item -Force
Get-ChildItem $ShotsDir -Filter "nl_gif_*.png" -ErrorAction SilentlyContinue | Remove-Item -Force

# Arm one-shot mediashow trigger (Showcase deletes it on init).
Set-Content -Path $TriggerFile -Value "mediashow" -Encoding Ascii

$beforeJava = @(Get-Process javaw -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Id)
Write-Host "[MediaShow] Launching Prism instance '$InstanceId' (offline mode)..."
Start-Process -FilePath $PrismExe -ArgumentList "-l `"$InstanceId`" -o `"$OfflineName`"" | Out-Null

$deadline = (Get-Date).AddSeconds($TimeoutSeconds)
$mcPid = $null
while ((Get-Date) -lt $deadline) {
    Start-Sleep -Seconds 2
    $nowJava = @(Get-Process javaw -ErrorAction SilentlyContinue | Where-Object { $beforeJava -notcontains $_.Id })
    if ($nowJava.Count -gt 0) {
        $mcPid = $nowJava[0].Id
        Write-Host "[MediaShow] Minecraft started (PID $mcPid); waiting for screenshots + GIF frames..."
        break
    }
}
if (-not $mcPid) {
    Remove-Item $TriggerFile -Force -ErrorAction SilentlyContinue
    throw "Minecraft (javaw) did not start within $TimeoutSeconds seconds."
}

while ((Get-Date) -lt $deadline) {
    Start-Sleep -Seconds 2
    if (-not (Get-Process -Id $mcPid -ErrorAction SilentlyContinue)) {
        break
    }
}

if (Get-Process -Id $mcPid -ErrorAction SilentlyContinue) {
    Stop-Process -Id $mcPid -Force -ErrorAction SilentlyContinue
    Remove-Item $TriggerFile -Force -ErrorAction SilentlyContinue
    throw "MediaShow timed out after $TimeoutSeconds seconds."
}

if (Test-Path $TempSave) { Remove-Item $TempSave -Recurse -Force }
Remove-Item $TriggerFile -Force -ErrorAction SilentlyContinue

$staticCount = (Get-ChildItem $ShotsDir -Filter "nl_media_*.png" -ErrorAction SilentlyContinue | Measure-Object).Count
$gifCount = (Get-ChildItem $ShotsDir -Filter "nl_gif_*.png" -ErrorAction SilentlyContinue | Measure-Object).Count
Write-Host "[MediaShow] Captured $staticCount static shots + $gifCount GIF frames in $ShotsDir"
if ($staticCount -lt 4 -or $gifCount -lt 108) {
    throw "Expected 4 static shots and 108 GIF frames, got static=$staticCount gif=$gifCount."
}

python -B (Join-Path $RepoRoot "tools\make_github_media.py") $ShotsDir (Join-Path $RepoRoot "docs\images")
if ($LASTEXITCODE -ne 0) { throw "make_github_media.py failed with exit code $LASTEXITCODE" }
