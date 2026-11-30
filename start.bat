@echo off
setlocal EnableExtensions

cd /d "%~dp0"
set "SELF_BAT=%~f0"

set "PROFILE=h2"
set "OPEN_BROWSER=true"
set "NO_PAUSE=false"
set "FORCE_RESTART=false"

:parse_args
if "%~1"=="" goto args_done
if /i "%~1"=="--no-browser" (
    set "OPEN_BROWSER=false"
) else if /i "%~1"=="--no-pause" (
    set "NO_PAUSE=true"
) else if /i "%~1"=="restart" (
    set "FORCE_RESTART=true"
) else if /i "%~1"=="--restart" (
    set "FORCE_RESTART=true"
) else (
    set "PROFILE=%~1"
)
shift
goto parse_args

:args_done
set "PS_TEMP=%TEMP%\oqms_start_%RANDOM%.ps1"

powershell -NoProfile -ExecutionPolicy Bypass -Command "$lines = Get-Content -LiteralPath '%SELF_BAT%'; $idx = [Array]::IndexOf($lines, '###PS_START###'); if ($idx -lt 0) { exit 1 }; $lines[($idx + 1)..($lines.Length - 1)] | Set-Content -Encoding UTF8 '%PS_TEMP%'"
if errorlevel 1 (
    echo [ERROR] Failed to initialize launcher script.
    if /i "%NO_PAUSE%"=="false" pause
    exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -File "%PS_TEMP%" -ProjectDir "%CD%" -Profile "%PROFILE%" -OpenBrowser "%OPEN_BROWSER%" -ForceRestart "%FORCE_RESTART%"
set "EXIT_CODE=%ERRORLEVEL%"

del /q "%PS_TEMP%" >nul 2>&1

if /i "%NO_PAUSE%"=="false" (
    echo.
    pause
)
exit /b %EXIT_CODE%

###PS_START###
param(
    [Parameter(Mandatory = $true)][string]$ProjectDir,
    [string]$Profile = "h2",
    [string]$OpenBrowser = "true",
    [string]$ForceRestart = "false"
)

$ErrorActionPreference = "Stop"

Write-Host "=================================================================" -ForegroundColor Cyan
Write-Host " Online Quiz Management System - Windows Launcher" -ForegroundColor Cyan
Write-Host " Active Profile : $Profile" -ForegroundColor Gray
Write-Host "=================================================================" -ForegroundColor Cyan

# 1. Check if port 8080 is already listening (and auto-restart if source code changed)
$portBusy = $false
try {
    $listening = netstat -ano | Select-String "127\.0\.0\.1:8080\s|0\.0\.0\.0:8080\s|\[::\]:8080\s" | Where-Object { $_ -match "LISTENING" }
    if ($listening) { $portBusy = $true }
} catch {}

$pidFileCheck = Join-Path $ProjectDir ".quiz-app.pid"
$staleServer = ($ForceRestart -eq "true")
if ($portBusy -and -not $staleServer -and (Test-Path $pidFileCheck)) {
    $pidTime = (Get-Item $pidFileCheck).LastWriteTime
    $newerThanRun = Get-ChildItem -Path (Join-Path $ProjectDir "src\main") -Recurse -File -ErrorAction SilentlyContinue |
        Where-Object { $_.LastWriteTime -gt $pidTime } |
        Select-Object -First 1
    if ($newerThanRun) { $staleServer = $true }
}

if ($portBusy -and $staleServer) {
    Write-Host "[RESTART] Stopping running instance to load latest changes..." -ForegroundColor Yellow
    $stopBat = Join-Path $ProjectDir "stop.bat"
    if (Test-Path $stopBat) {
        & cmd.exe /c "`"$stopBat`" --no-pause" | Out-Null
    }
    $portBusy = $false
}

if ($portBusy) {
    Write-Host "[INFO] Server is already listening on port 8080." -ForegroundColor Yellow
    Write-Host "       Run stop.bat first (or 'start.bat restart') to reload." -ForegroundColor Yellow
    if ($OpenBrowser -eq "true") {
        Start-Process "http://localhost:8080"
    }
    exit 0
}

# 2. Locate JDK 21 or JDK 17 (preferred for Spring Boot 3.3.4 compatibility)
function Find-JavaToolchain {
    $candidates = @()
    $searchRoots = @(
        "C:\Program Files\Microsoft",
        "C:\Program Files\Eclipse Adoptium",
        "C:\Program Files\Java"
    )
    foreach ($root in $searchRoots) {
        if (Test-Path $root) {
            Get-ChildItem -Path $root -Directory -ErrorAction SilentlyContinue |
                Where-Object { $_.Name -match "^jdk-(21|17)" } |
                Sort-Object Name -Descending |
                ForEach-Object { $candidates += $_.FullName }
        }
    }
    if ($env:JAVA_HOME) { $candidates += $env:JAVA_HOME }

    foreach ($homeDir in $candidates) {
        $j = Join-Path $homeDir "bin\java.exe"
        $jc = Join-Path $homeDir "bin\javac.exe"
        if ((Test-Path $j) -and (Test-Path $jc)) {
            return @{ Java = $j; Javac = $jc }
        }
    }

    $cmdJava = Get-Command java.exe -ErrorAction SilentlyContinue
    $cmdJavac = Get-Command javac.exe -ErrorAction SilentlyContinue
    if ($cmdJava -and $cmdJavac) {
        return @{ Java = $cmdJava.Source; Javac = $cmdJavac.Source }
    }
    throw "No JDK (Java 17 or 21) found. Please install JDK 17/21 or set JAVA_HOME."
}

$jdk = Find-JavaToolchain
Write-Host "[OK] Using Java: $($jdk.Java)" -ForegroundColor Green

# 3. Resolve runtime classpath from pom.xml + local .m2 repository
$m2Repo = Join-Path $env:USERPROFILE ".m2\repository"
$pomPath = Join-Path $ProjectDir "pom.xml"

if (-not (Test-Path (Join-Path $m2Repo "org\springframework\boot\spring-boot-starter-parent\3.3.4"))) {
    $mvnCmd = Get-Command mvn -ErrorAction SilentlyContinue
    if ($mvnCmd) {
        Write-Host "[INFO] Downloading Maven dependencies via mvn..." -ForegroundColor Yellow
        & $mvnCmd.Source -f $pomPath compile
        if ($LASTEXITCODE -ne 0) { throw "Maven compile failed." }
    } else {
        throw "Local Maven cache (~/.m2/repository) is missing Spring Boot 3.3.4 dependencies and 'mvn' was not found on PATH."
    }
}

function Get-PomFile([string]$g, [string]$a, [string]$v) {
    $gPath = $g.Replace('.', '\')
    return "$m2Repo\$gPath\$a\$v\$a-$v.pom"
}

function Get-JarFile([string]$g, [string]$a, [string]$v) {
    $gPath = $g.Replace('.', '\')
    return "$m2Repo\$gPath\$a\$v\$a-$v.jar"
}

function Resolve-Props([string]$val, [hashtable]$props) {
    if ([string]::IsNullOrEmpty($val)) { return $val }
    for ($i = 0; $i -lt 5; $i++) {
        if ($val -notmatch '\$\{') { break }
        $updated = [regex]::Replace($val, '\$\{([^}]+)\}', {
            param($m)
            $k = $m.Groups[1].Value
            if ($props.ContainsKey($k)) { return $props[$k] }
            return $m.Value
        })
        if ($updated -eq $val) { break }
        $val = $updated
    }
    return $val
}

$script:PomCache = @{}
$script:SeenBoms = @{}

function Load-PomModel([string]$path) {
    if ($script:PomCache.ContainsKey($path)) { return $script:PomCache[$path] }
    [xml]$xml = Get-Content -LiteralPath $path -Encoding UTF8
    $proj = $xml.project

    $props = @{}
    $depMgmt = @{}

    if ($proj.parent) {
        $pg = $proj.parent.groupId.Trim()
        $pa = $proj.parent.artifactId.Trim()
        $pv = $proj.parent.version.Trim()
        $parentPom = Get-PomFile $pg $pa $pv
        if (Test-Path $parentPom) {
            $pm = Load-PomModel $parentPom
            foreach ($k in $pm.Props.Keys) { $props[$k] = $pm.Props[$k] }
            foreach ($k in $pm.DepMgmt.Keys) { $depMgmt[$k] = $pm.DepMgmt[$k] }
        }
    }

    if ($proj.version) { $props["project.version"] = $proj.version.Trim() }
    if ($proj.groupId) { $props["project.groupId"] = $proj.groupId.Trim() }
    if ($proj.artifactId) { $props["project.artifactId"] = $proj.artifactId.Trim() }

    if ($proj.properties) {
        foreach ($node in $proj.properties.ChildNodes) {
            if ($node.NodeType -eq [System.Xml.XmlNodeType]::Element) {
                $props[$node.LocalName] = Resolve-Props $node.InnerText.Trim() $props
            }
        }
        foreach ($k in @($props.Keys)) {
            $props[$k] = Resolve-Props $props[$k] $props
        }
    }

    if ($proj.dependencyManagement -and $proj.dependencyManagement.dependencies) {
        foreach ($dep in $proj.dependencyManagement.dependencies.dependency) {
            $g = Resolve-Props ($dep.groupId + "").Trim() $props
            $a = Resolve-Props ($dep.artifactId + "").Trim() $props
            $v = Resolve-Props ($dep.version + "").Trim() $props
            $sc = Resolve-Props ($dep.scope + "").Trim() $props
            $tp = Resolve-Props ($dep.type + "").Trim() $props
            if ($sc -eq "import" -and $tp -eq "pom") {
                $bk = "$g`:$a`:$v"
                if (-not $script:SeenBoms.ContainsKey($bk)) {
                    $script:SeenBoms[$bk] = $true
                    $bp = Get-PomFile $g $a $v
                    if (Test-Path $bp) {
                        $bm = Load-PomModel $bp
                        foreach ($mk in $bm.DepMgmt.Keys) {
                            if (-not $depMgmt.ContainsKey($mk)) { $depMgmt[$mk] = $bm.DepMgmt[$mk] }
                        }
                    }
                }
            } elseif ($g -and $a -and $v) {
                $mk = "$g`:$a"
                if (-not $depMgmt.ContainsKey($mk)) { $depMgmt[$mk] = $v }
            }
        }
    }

    $model = @{ Props = $props; DepMgmt = $depMgmt; Root = $proj }
    $script:PomCache[$path] = $model
    return $model
}

$rootModel = Load-PomModel $pomPath
$bomMgmt = $rootModel.DepMgmt
$resolved = @{}
$queue = [System.Collections.Generic.Queue[object]]::new()
$visited = @{}

function Enqueue-Deps($projNode, [hashtable]$localProps, [hashtable]$exclusions, [bool]$isRoot) {
    if (-not $projNode.dependencies) { return }
    foreach ($dep in $projNode.dependencies.dependency) {
        $g = Resolve-Props ($dep.groupId + "").Trim() $localProps
        $a = Resolve-Props ($dep.artifactId + "").Trim() $localProps
        $v = Resolve-Props ($dep.version + "").Trim() $localProps
        $sc = Resolve-Props ($dep.scope + "").Trim() $localProps
        if (-not $sc) { $sc = "compile" }
        $opt = (Resolve-Props ($dep.optional + "").Trim() $localProps) -eq "true"

        if ($sc -in @("test", "provided", "system")) { continue }
        if ((-not $isRoot) -and $opt) { continue }

        $key = "$g`:$a"
        if ($exclusions.ContainsKey($key) -or $exclusions.ContainsKey("$g`:*") -or $exclusions.ContainsKey("*:*")) { continue }

        if ($bomMgmt.ContainsKey($key)) { $v = $bomMgmt[$key] }
        if (-not $g -or -not $a -or -not $v) { continue }

        $childEx = @{}
        foreach ($ek in $exclusions.Keys) { $childEx[$ek] = $true }
        if ($dep.exclusions) {
            foreach ($ex in $dep.exclusions.exclusion) {
                $eg = Resolve-Props ($ex.groupId + "").Trim() $localProps
                $ea = Resolve-Props ($ex.artifactId + "").Trim() $localProps
                $childEx["$eg`:$ea"] = $true
            }
        }

        if (-not $resolved.ContainsKey($key)) {
            $resolved[$key] = $v
            $queue.Enqueue(@{ G = $g; A = $a; V = $v; Ex = $childEx })
        }
    }
}

Enqueue-Deps $rootModel.Root $rootModel.Props @{} $true
while ($queue.Count -gt 0) {
    $item = $queue.Dequeue()
    $vk = "$($item.G):$($item.A):$($item.V)"
    if ($visited.ContainsKey($vk)) { continue }
    $visited[$vk] = $true
    $dp = Get-PomFile $item.G $item.A $item.V
    if (-not (Test-Path $dp)) { continue }
    $dm = Load-PomModel $dp
    Enqueue-Deps $dm.Root $dm.Props $item.Ex $false
}

$jars = @()
foreach ($k in ($resolved.Keys | Sort-Object)) {
    $parts = $k -split ':'
    $jar = Get-JarFile $parts[0] $parts[1] $resolved[$k]
    if (Test-Path $jar) { $jars += $jar }
}

$classesDir = Join-Path $ProjectDir "target\classes"
$mainClassFile = Join-Path $classesDir "com\quiz\OnlineQuizApplication.class"
$srcJavaDir = Join-Path $ProjectDir "src\main\java"
$srcResDir = Join-Path $ProjectDir "src\main\resources"

# 4. Recompile only if classes are missing or any source/resource changed
$needsCompile = -not (Test-Path $mainClassFile)
if (-not $needsCompile) {
    $classTime = (Get-Item $mainClassFile).LastWriteTime
    $newerSrc = Get-ChildItem -Path $srcJavaDir, $srcResDir -Recurse -File |
        Where-Object { $_.LastWriteTime -gt $classTime } |
        Select-Object -First 1
    if ($newerSrc) { $needsCompile = $true }
}

$cp = ($jars -join [System.IO.Path]::PathSeparator)

if ($needsCompile) {
    Write-Host "[BUILD] Compiling project sources..." -ForegroundColor Yellow
    if (-not (Test-Path $classesDir)) { New-Item -ItemType Directory -Path $classesDir -Force | Out-Null }
    Copy-Item -Path "$srcResDir\*" -Destination $classesDir -Recurse -Force

    $javaFiles = Get-ChildItem -Path $srcJavaDir -Recurse -Filter "*.java" |
        ForEach-Object { '"' + $_.FullName.Replace('\', '/') + '"' }
    $sourcesArg = Join-Path $env:TEMP "oqms_sources.txt"
    [System.IO.File]::WriteAllLines($sourcesArg, $javaFiles, (New-Object System.Text.UTF8Encoding $false))

    & $jdk.Javac -encoding UTF-8 -parameters --release 17 -cp $cp -d $classesDir "@$sourcesArg"
    $compileExit = $LASTEXITCODE
    Remove-Item $sourcesArg -ErrorAction SilentlyContinue
    if ($compileExit -ne 0) {
        throw "Java compilation failed."
    }
    Write-Host "[OK] Compilation succeeded." -ForegroundColor Green
} else {
    Write-Host "[OK] Compiled classes are up to date." -ForegroundColor Green
}

$fullCp = "$classesDir$([System.IO.Path]::PathSeparator)$cp"

# 5. Start Spring Boot application in background and save PID
$logsDir = Join-Path $ProjectDir "logs"
if (-not (Test-Path $logsDir)) { New-Item -ItemType Directory -Path $logsDir -Force | Out-Null }
$outLog = Join-Path $logsDir "app.log"
$errLog = Join-Path $logsDir "app-error.log"
$pidFile = Join-Path $ProjectDir ".quiz-app.pid"

Write-Host "[START] Launching OnlineQuizApplication (profile: $Profile)..." -ForegroundColor Cyan
$proc = Start-Process -FilePath $jdk.Java `
    -ArgumentList @("-cp", $fullCp, "com.quiz.OnlineQuizApplication", "--spring.profiles.active=$Profile") `
    -WorkingDirectory $ProjectDir `
    -RedirectStandardOutput $outLog `
    -RedirectStandardError $errLog `
    -WindowStyle Hidden `
    -PassThru

$proc.Id | Set-Content -Encoding ASCII $pidFile

# 6. Wait for HTTP health endpoint
$ready = $false
$deadline = (Get-Date).AddSeconds(60)
while ((Get-Date) -lt $deadline) {
    if ($proc.HasExited) { break }
    try {
        $resp = Invoke-WebRequest -Uri "http://127.0.0.1:8080/servlets/db-health?format=json" -UseBasicParsing -TimeoutSec 2
        if ($resp.StatusCode -eq 200) {
            $ready = $true
            break
        }
    } catch {}
    Start-Sleep -Milliseconds 500
}

if (-not $ready) {
    Write-Host "[ERROR] Server failed to become ready within timeout." -ForegroundColor Red
    if (-not $proc.HasExited) {
        Stop-Process -Id $proc.Id -Force -ErrorAction SilentlyContinue
    }
    Remove-Item $pidFile -ErrorAction SilentlyContinue
    if (Test-Path $outLog) {
        Write-Host "--- logs/app.log ---" -ForegroundColor DarkGray
        Get-Content $outLog -Tail 30
    }
    if ((Test-Path $errLog) -and ((Get-Item $errLog).Length -gt 0)) {
        Write-Host "--- logs/app-error.log ---" -ForegroundColor DarkGray
        Get-Content $errLog -Tail 30
    }
    exit 1
}

Write-Host ""
Write-Host "=================================================================" -ForegroundColor Green
Write-Host " Online Quiz Management System is RUNNING! (PID: $($proc.Id))" -ForegroundColor Green
Write-Host "=================================================================" -ForegroundColor Green
Write-Host " Application URL:      http://localhost:8080"
Write-Host "-----------------------------------------------------------------"
Write-Host " Demo Accounts:"
Write-Host "   Admin:   admin   / admin123"
Write-Host "   Creator: teacher / teacher123"
Write-Host "   Student: student / student123"
Write-Host "-----------------------------------------------------------------"
Write-Host " Logs: logs\app.log | Run stop.bat to stop the server."
Write-Host "=================================================================" -ForegroundColor Green

if ($OpenBrowser -eq "true") {
    Start-Process "http://localhost:8080"
}
exit 0
