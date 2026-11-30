@echo off
setlocal EnableExtensions

cd /d "%~dp0"
set "SELF_BAT=%~f0"

set "NO_PAUSE=false"
if /i "%~1"=="--no-pause" set "NO_PAUSE=true"

set "PS_TEMP=%TEMP%\oqms_stop_%RANDOM%.ps1"

powershell -NoProfile -ExecutionPolicy Bypass -Command "$lines = Get-Content -LiteralPath '%SELF_BAT%'; $idx = [Array]::IndexOf($lines, '###PS_START###'); if ($idx -lt 0) { exit 1 }; $lines[($idx + 1)..($lines.Length - 1)] | Set-Content -Encoding UTF8 '%PS_TEMP%'"
if errorlevel 1 (
    echo [ERROR] Failed to initialize stop script.
    if /i "%NO_PAUSE%"=="false" pause
    exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -File "%PS_TEMP%" -ProjectDir "%CD%"
set "EXIT_CODE=%ERRORLEVEL%"

del /q "%PS_TEMP%" >nul 2>&1

if /i "%NO_PAUSE%"=="false" (
    echo.
    pause
)
exit /b %EXIT_CODE%

###PS_START###
param(
    [Parameter(Mandatory = $true)][string]$ProjectDir
)

$ErrorActionPreference = "SilentlyContinue"
$pidFile = Join-Path $ProjectDir ".quiz-app.pid"
$stoppedAny = $false

Write-Host "=================================================================" -ForegroundColor Cyan
Write-Host " Stopping Online Quiz Management System..." -ForegroundColor Cyan
Write-Host "=================================================================" -ForegroundColor Cyan

# 1. Stop PID recorded in .quiz-app.pid
if (Test-Path $pidFile) {
    $rawPid = (Get-Content -LiteralPath $pidFile -Raw).Trim()
    if ($rawPid -match '^\d+$') {
        $targetPid = [int]$rawPid
        $proc = Get-Process -Id $targetPid
        if ($proc) {
            Write-Host "[STOP] Terminating tracked process PID $targetPid ($($proc.ProcessName))..." -ForegroundColor Yellow
            & taskkill /PID $targetPid /T /F | Out-Null
            $stoppedAny = $true
        }
    }
    Remove-Item -LiteralPath $pidFile -Force
}

# 2. Check for any Java process still listening on port 8080
$lines = netstat -ano | Select-String "127\.0\.0\.1:8080\s|0\.0\.0\.0:8080\s|\[::\]:8080\s" | Where-Object { $_ -match "LISTENING" }
foreach ($line in $lines) {
    if ($line.ToString().Trim() -match '\s(\d+)$') {
        $listenPid = [int]$Matches[1]
        if ($listenPid -gt 0) {
            $p = Get-Process -Id $listenPid
            if ($p -and $p.ProcessName -match '^java') {
                Write-Host "[STOP] Terminating process listening on port 8080 (PID $listenPid)..." -ForegroundColor Yellow
                & taskkill /PID $listenPid /T /F | Out-Null
                $stoppedAny = $true
            } else {
                Write-Host "[WARN] Non-Java process (PID $listenPid) is using port 8080; skipped." -ForegroundColor DarkYellow
            }
        }
    }
}

Start-Sleep -Milliseconds 500
$stillListening = netstat -ano | Select-String "127\.0\.0\.1:8080\s|0\.0\.0\.0:8080\s|\[::\]:8080\s" | Where-Object { $_ -match "LISTENING" }

if ($stillListening) {
    Write-Host "[WARN] Port 8080 is still occupied." -ForegroundColor Red
    exit 1
}

if ($stoppedAny) {
    Write-Host "[OK] Online Quiz Management System stopped and port 8080 is free." -ForegroundColor Green
} else {
    Write-Host "[INFO] No running QuizMaster server found on port 8080." -ForegroundColor Gray
}
exit 0
