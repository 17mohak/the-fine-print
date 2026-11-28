<#
.SYNOPSIS
  Starts the CIA-3 Evidence Integrity Lab demo (cia-demo) on loopback and opens it in the default browser.

.DESCRIPTION
  - Finds the repository root from this script's location.
  - Checks that Java 21 is available (JAVA_HOME first, then PATH).
  - Picks a free loopback port, preferring 8095 (then 8096-8110). If the demo is already running on one of
    those ports it is reused, not started twice.
  - Builds the demo jar with the Gradle wrapper (fast when up to date; works offline once dependencies are cached).
  - Starts the jar bound to 127.0.0.1 only, waits until it answers, opens the browser, and keeps running until
    you press Ctrl+C in this window. Only the process this script started is ever stopped.

  No Docker, database, external API, LLM or secret is used. All data is synthetic.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File ops\scripts\start-demo.ps1

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File ops\scripts\start-demo.ps1 -SkipBuild -NoBrowser
#>
[CmdletBinding()]
param(
    [int]$PreferredPort = 8095,
    [switch]$SkipBuild,
    [switch]$NoBrowser,
    [int]$TimeoutSeconds = 90
)

$ErrorActionPreference = 'Stop'
$PageMarker = 'Evidence Integrity Lab'

function Write-Step([string]$Message) { Write-Host "[demo] $Message" }
function Stop-WithError([string]$Message) {
    Write-Host ""
    Write-Host "[demo] ERROR: $Message" -ForegroundColor Red
    exit 1
}

# ---------- Repository root ----------
$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
if (-not (Test-Path (Join-Path $RepoRoot 'gradlew.bat')) -or -not (Test-Path (Join-Path $RepoRoot 'cia\cia-demo'))) {
    Stop-WithError "Could not find the repository root (expected gradlew.bat and cia\cia-demo under $RepoRoot)."
}
Write-Step "Repository: $RepoRoot"

# ---------- Java 21 ----------
function Get-JavaInfo([string]$JavaExe) {
    # Returns @{ Major; Home }. Home is the real JDK folder: on Windows the java.exe on PATH is often a launcher
    # stub (for example Oracle's javapath) that starts the real JVM as a child process, which would make the
    # server's PID unknown to this script.
    $info = @{ Major = 0; Home = $null }
    try {
        $psi = New-Object System.Diagnostics.ProcessStartInfo
        $psi.FileName = $JavaExe
        $psi.Arguments = '-XshowSettings:properties -version'
        $psi.UseShellExecute = $false
        $psi.RedirectStandardError = $true
        $psi.RedirectStandardOutput = $true
        $psi.CreateNoWindow = $true
        $p = [System.Diagnostics.Process]::Start($psi)
        $text = $p.StandardError.ReadToEnd() + $p.StandardOutput.ReadToEnd()
        $p.WaitForExit()
        if ($text -match 'version "(\d+)') { $info.Major = [int]$Matches[1] }
        if ($text -match '(?m)^\s*java\.home = (.+?)\s*$') { $info.Home = $Matches[1] }
    } catch { }
    return $info
}

$JavaExe = $null
if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
    $JavaExe = Join-Path $env:JAVA_HOME 'bin\java.exe'
} else {
    $cmd = Get-Command java -ErrorAction SilentlyContinue
    if ($cmd) { $JavaExe = $cmd.Source }
}
if (-not $JavaExe) {
    Stop-WithError "Java was not found. Install JDK 21 and either put it on PATH or set JAVA_HOME."
}
$JavaInfo = Get-JavaInfo $JavaExe
if ($JavaInfo.Major -ne 21) {
    Stop-WithError "JDK 21 is required, but $JavaExe reports version $($JavaInfo.Major). Set JAVA_HOME to a JDK 21 folder."
}
if ($JavaInfo.Home -and (Test-Path (Join-Path $JavaInfo.Home 'bin\java.exe'))) {
    $JavaExe = Join-Path $JavaInfo.Home 'bin\java.exe'
}
Write-Step "Java 21: $JavaExe"

# ---------- Port selection ----------
function Test-DemoAt([int]$Port) {
    try {
        $r = Invoke-WebRequest -Uri "http://127.0.0.1:$Port/" -UseBasicParsing -TimeoutSec 3
        return ($r.StatusCode -eq 200 -and $r.Content -like "*$PageMarker*")
    } catch { return $false }
}

function Test-PortFree([int]$Port) {
    try {
        $listening = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
        if ($listening) { return $false }
    } catch { }
    $listener = $null
    try {
        $listener = New-Object System.Net.Sockets.TcpListener([System.Net.IPAddress]::Loopback, $Port)
        $listener.ExclusiveAddressUse = $true
        $listener.Start()
        return $true
    } catch {
        return $false
    } finally {
        if ($listener) { $listener.Stop() }
    }
}

$Candidates = @($PreferredPort) + (8096..8110 | Where-Object { $_ -ne $PreferredPort })
# Only ports something is listening on can already hold the demo. Probing closed ports over HTTP is slow on
# Windows (a refused loopback connection is retried for about two seconds), so they are skipped.
foreach ($p in $Candidates) {
    if ((Test-PortFree $p)) { continue }
    if (Test-DemoAt $p) {
        $url = "http://127.0.0.1:$p/"
        Write-Step "The demo is already running at $url (not starting a second copy)."
        if (-not $NoBrowser) { Start-Process $url }
        Write-Host ""
        Write-Host "  URL:  $url" -ForegroundColor Green
        Write-Host "  Stop: press Ctrl+C in the window that started it."
        exit 0
    }
}
$Port = $null
foreach ($p in $Candidates) {
    if (Test-PortFree $p) { $Port = $p; break }
    Write-Step "Port $p is in use by another program; trying the next one."
}
if (-not $Port) { Stop-WithError "No free port between 8095 and 8110." }
$Url = "http://127.0.0.1:$Port/"

# ---------- Build the jar ----------
$LibsDir = Join-Path $RepoRoot 'cia\cia-demo\build\libs'
function Get-DemoJar {
    if (-not (Test-Path $LibsDir)) { return $null }
    Get-ChildItem -Path $LibsDir -Filter 'cia-demo-*.jar' |
        Where-Object { $_.Name -notlike '*-plain.jar' } |
        Sort-Object LastWriteTime -Descending | Select-Object -First 1
}

if (-not $SkipBuild) {
    Write-Step "Building the demo jar (Gradle wrapper; quick when nothing has changed)..."
    Push-Location $RepoRoot
    try {
        & (Join-Path $RepoRoot 'gradlew.bat') ':cia:cia-demo:bootJar' '--console=plain' '--quiet'
        $gradleExit = $LASTEXITCODE
    } finally { Pop-Location }
    if ($gradleExit -ne 0) {
        if (Get-DemoJar) {
            Write-Host "[demo] WARNING: the Gradle build failed (exit $gradleExit); using the existing jar." -ForegroundColor Yellow
        } else {
            Stop-WithError "The Gradle build failed (exit $gradleExit) and no demo jar exists yet. Run .\gradlew.bat :cia:cia-demo:bootJar to see why."
        }
    }
}
$Jar = Get-DemoJar
if (-not $Jar) { Stop-WithError "No demo jar in $LibsDir. Run without -SkipBuild." }
Write-Step "Jar: $($Jar.FullName)"

# ---------- Start the server (loopback only) ----------
$LogDir = Join-Path $RepoRoot 'build\demo-logs'
New-Item -ItemType Directory -Force -Path $LogDir | Out-Null
$OutLog = Join-Path $LogDir "cia-demo-$Port.out.log"
$ErrLog = Join-Path $LogDir "cia-demo-$Port.err.log"

$JavaArgs = @('-jar', "`"$($Jar.FullName)`"", '--server.address=127.0.0.1', "--server.port=$Port")
Write-Step "Starting the server on $Url (loopback only)..."
$Server = Start-Process -FilePath $JavaExe -ArgumentList $JavaArgs -WorkingDirectory $RepoRoot `
    -NoNewWindow -PassThru -RedirectStandardOutput $OutLog -RedirectStandardError $ErrLog

function Show-LogTail {
    foreach ($f in @($OutLog, $ErrLog)) {
        if ((Test-Path $f) -and (Get-Item $f).Length -gt 0) {
            Write-Host "---- last lines of $f ----"
            Get-Content $f -Tail 25 | ForEach-Object { Write-Host $_ }
        }
    }
}

try {
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    $ready = $false
    while ((Get-Date) -lt $deadline) {
        if ($Server.HasExited) { break }
        if (Test-DemoAt $Port) { $ready = $true; break }
        Start-Sleep -Milliseconds 500
    }
    if (-not $ready) {
        Show-LogTail
        if ($Server.HasExited) { Stop-WithError "The server exited during start-up (exit code $($Server.ExitCode)). See the log above." }
        Stop-WithError "The server did not answer on $Url within $TimeoutSeconds s. See the log above."
    }

    if (-not $NoBrowser) { Start-Process $Url }
    Write-Host ""
    Write-Host "  THE FINE PRINT - Evidence Integrity Lab is running" -ForegroundColor Green
    Write-Host "  URL:     $Url" -ForegroundColor Green
    Write-Host "  Server:  PID $($Server.Id), bound to 127.0.0.1:$Port only"
    Write-Host "  Logs:    $OutLog"
    Write-Host "  Verify:  powershell -ExecutionPolicy Bypass -File `"$(Join-Path $RepoRoot 'ops\scripts\verify-demo.ps1')`" -Port $Port"
    Write-Host "  Stop:    press Ctrl+C in this window (or close it)."
    Write-Host ""

    while (-not $Server.HasExited) { Start-Sleep -Seconds 1 }
    Write-Host "[demo] The server stopped (exit code $($Server.ExitCode))."
    Show-LogTail
} finally {
    # Only ever stop the process this script started.
    if ($Server -and -not $Server.HasExited) {
        Write-Step "Stopping the demo server (PID $($Server.Id))..."
        Stop-Process -Id $Server.Id -ErrorAction SilentlyContinue
    }
}
