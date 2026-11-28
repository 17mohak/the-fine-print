<#
.SYNOPSIS
  Checks a running Evidence Integrity Lab demo and replays the synthetic sample requests against it.

.DESCRIPTION
  1. The page, script and stylesheet are served (HTTP 200) from 127.0.0.1.
  2. The port is not listening on any non-loopback address.
  3. ops/scripts/replay_samples.py --check: every request in data/samples/requests returns its recorded response.
  Read-only: it never starts or stops anything. Exit code 0 only if every check passes.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File ops\scripts\verify-demo.ps1 -Port 8095
#>
[CmdletBinding()]
param([int]$Port = 8095)

$ErrorActionPreference = 'Stop'
$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$Base = "http://127.0.0.1:$Port"
$failures = 0

function Report([bool]$Ok, [string]$What) {
    if ($Ok) { Write-Host "ok   $What" } else { Write-Host "FAIL $What" -ForegroundColor Red; $script:failures++ }
}

foreach ($path in @('/', '/app.js', '/styles.css')) {
    try {
        $r = Invoke-WebRequest -Uri ($Base + $path) -UseBasicParsing -TimeoutSec 5
        $ok = $r.StatusCode -eq 200
        if ($path -eq '/') { $ok = $ok -and ($r.Content -like '*Evidence Integrity Lab*') }
        Report $ok "GET $path -> HTTP $($r.StatusCode)"
    } catch {
        Report $false "GET $path -> $($_.Exception.Message)"
    }
}

try {
    $listeners = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
    if ($listeners) {
        $exposed = $listeners | Where-Object { $_.LocalAddress -notin @('127.0.0.1', '::1') }
        Report (-not $exposed) ("listening on " + (($listeners | ForEach-Object { $_.LocalAddress }) -join ', ') + " (loopback only)")
    } else {
        Report $false "nothing is listening on port $Port"
    }
} catch {
    Write-Host "skip bind-address check (Get-NetTCPConnection unavailable)"
}

$python = Get-Command python -ErrorAction SilentlyContinue
$pyArgs = @()
if (-not $python) { $python = Get-Command py -ErrorAction SilentlyContinue; $pyArgs = @('-3') }
if (-not $python) {
    Report $false "Python 3 not found: cannot replay the samples"
} else {
    Write-Host ""
    & $python.Source @pyArgs (Join-Path $RepoRoot 'ops\scripts\replay_samples.py') --base-url $Base --check
    Report ($LASTEXITCODE -eq 0) "sample replay (replay_samples.py --check)"
}

Write-Host ""
if ($failures -eq 0) { Write-Host "ALL CHECKS PASSED for $Base" -ForegroundColor Green; exit 0 }
Write-Host "$failures CHECK(S) FAILED for $Base" -ForegroundColor Red
exit 1
