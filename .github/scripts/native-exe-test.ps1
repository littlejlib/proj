# Runs the release exe (a jr launcher with proj's GraalVM library baked in) on a scratch profile in CI, with the library
# served from the release folder by a local web server (jr takes a local http address through -Xjr:native.url; the baked
# address is the GitHub release, which does not exist before the release is published). Checks that the NATIVE library ran
# (jr's log), the cache on the second run, the exit codes, the daemon, install and uninstall. Never run it on a developer
# machine's own profile: it installs and uninstalls.
param(
    [Parameter(Mandatory)][string]$Exe,
    [Parameter(Mandatory)][string]$ReleaseDir,
    [int]$Port = 8099
)
$ErrorActionPreference = 'Stop'
$Exe = (Resolve-Path $Exe).Path
$ReleaseDir = (Resolve-Path $ReleaseDir).Path
$zip = (Get-ChildItem $ReleaseDir -Filter 'proj-windows-x86_64-*.dll.zip' | Select-Object -First 1).Name
if (-not $zip) { throw "no proj-windows-x86_64-*.dll.zip in $ReleaseDir" }
$url = "-Xjr:native.url=http://127.0.0.1:$Port/$zip"
$work = Join-Path $env:RUNNER_TEMP 'native-exe-test'
Remove-Item $work -Recurse -Force -ErrorAction SilentlyContinue
$cache = Join-Path $work 'cache'; $home2 = Join-Path $work 'home'; $log = Join-Path $work 'jr.log'
New-Item -ItemType Directory -Force "$home2\littlejlib\proj", "$work\code\acme\billing", $cache | Out-Null
Set-Content "$work\code\acme\billing\pom.xml" '<project><modelVersion>4.0.0</modelVersion><groupId>io.github.acme</groupId><artifactId>acme-billing</artifactId><version>1.0</version></project>'
$code = ($work.Replace('\', '/')) + '/code'
Set-Content "$home2\littlejlib\proj\Settings.toml" "codebase.primary = ['$code']`ncodebase.mirror = []`nglobalHotkey = 'off'"
$env:JR_NATIVE_CACHE_DIR = $cache
$h = "-Duser.home=$home2"
$log1 = "-Xjr:log.file=$log"
$lvl = '-Xjr:log.level=info'

$server = Start-Process jwebserver -ArgumentList '-b', '127.0.0.1', '-p', $Port, '-d', $ReleaseDir -PassThru -WindowStyle Hidden
Start-Sleep 2
function Need($ok, $what) { if (-not $ok) { Get-Content $log -ErrorAction SilentlyContinue | Select-Object -Last 40; throw "FAILED: $what" } else { "ok: $what" } }
try {
    # 1. first run: downloads, verifies, extracts and runs the library
    Remove-Item $log -ErrorAction SilentlyContinue
    $out = & $Exe $url $log1 $lvl $h --version 2>&1 | Out-String
    $out.Trim()
    Need ($LASTEXITCODE -eq 0) '--version exit 0 (first run)'
    $text = Get-Content $log -Raw
    Need ($text -match 'isolate created') 'first run ran the native library'
    Need ($text -notmatch 'not used, the jar runs') 'first run did not fall back to the jar'
    Need ((Get-ChildItem $cache -Recurse -Filter '*.dll').Count -eq 1) 'one library in the cache slot'
    Need ($out -match 'proj 0\.3') 'version printed'

    # 2. second run: from the cache, server stopped
    Stop-Process $server -Force; $server = $null; Start-Sleep 1
    Remove-Item $log
    & $Exe $log1 $lvl $h --version | Out-Null
    Need ($LASTEXITCODE -eq 0) '--version exit 0 (second run, from the cache, no server)'
    Need ((Get-Content $log -Raw) -match 'native: cached') 'second run used the cache'

    # 3. commands and exit codes
    & $Exe $h scan | Out-Null; Need ($LASTEXITCODE -eq 0) 'scan'
    (& $Exe $h list | Out-String) -match 'acme-billing' | Out-Null; Need ($LASTEXITCODE -eq 0) 'list'
    & $Exe $h prp guide | Out-Null; Need ($LASTEXITCODE -eq 0) 'prp guide'
    & $Exe $h config get scanDepth; Need ($LASTEXITCODE -eq 0) 'config get'
    & $Exe $h cct index | Out-Null; Need ($LASTEXITCODE -eq 0) 'cct index'
    & $Exe $h bogus-cmd 2>$null | Out-Null; Need ($LASTEXITCODE -eq 2) 'a usage error exits 2'
    & $Exe $h daemon start; Need ($LASTEXITCODE -eq 0) 'daemon start'
    & $Exe $h daemon status; Need ($LASTEXITCODE -eq 0) 'daemon status'
    (& $Exe $h list | Out-String) -match 'acme-billing' | Out-Null; Need ($LASTEXITCODE -eq 0) 'list through the daemon'
    & $Exe $h daemon stop; Need ($LASTEXITCODE -eq 0) 'daemon stop'

    # 4. install on a profile nothing installed into, run the installed exe, uninstall
    $server = Start-Process jwebserver -ArgumentList '-b', '127.0.0.1', '-p', $Port, '-d', $ReleaseDir -PassThru -WindowStyle Hidden
    Start-Sleep 2
    if (Test-Path "$env:LOCALAPPDATA\Programs") { Remove-Item "$env:LOCALAPPDATA\Programs" -Recurse -Force }
    & $Exe $url '-Xjr:yes' install < $null; Need ($LASTEXITCODE -eq 0) 'install'
    $inst = "$env:LOCALAPPDATA\Programs\proj\proj.exe"
    Need (Test-Path $inst) 'installed exe exists'
    & $inst $url $h prp guide | Out-Null; Need ($LASTEXITCODE -eq 0) 'installed exe runs'
    & $inst $url $h uninstall < $null; Need ($LASTEXITCODE -eq 0) 'uninstall'
    Start-Sleep 8
    Need (-not (Test-Path "$env:LOCALAPPDATA\Programs\proj")) 'the install folder is gone'
} finally {
    if ($server) { Stop-Process $server -Force -ErrorAction SilentlyContinue }
    Get-Process proj -ErrorAction SilentlyContinue | Stop-Process -Force
}
"native exe test passed"
