# Builds MCA Lifetimes 1.3.0+26.2 on Windows PowerShell / PowerShell 7.
# Requires JDK 25 and the environment variables documented in README.md.
#
#   .\build.ps1            check language, face alpha, compile and package build\lifetimes-fabric-1.3.0+26.2.jar
#   .\build.ps1 -Check     checks only, no jar

param(
    [switch]$Check
)

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot

$meta = Get-Content -LiteralPath (Join-Path $root 'src\main\resources\fabric.mod.json') -Raw -Encoding utf8 | ConvertFrom-Json
$out = Join-Path $root ("build\lifetimes-fabric-{0}.jar" -f $meta.version)

if ($env:JAVA_HOME) {
    $jdk = $env:JAVA_HOME.Trim('"')
} else {
    $javacCmd = Get-Command javac.exe -ErrorAction SilentlyContinue
    if (-not $javacCmd) { throw 'JDK 25 not found. Set JAVA_HOME or add javac.exe to PATH.' }
    $jdk = Split-Path -Parent (Split-Path -Parent $javacCmd.Source)
}

$javac = Join-Path $jdk 'bin\javac.exe'
$jarTool = Join-Path $jdk 'bin\jar.exe'
if (-not (Test-Path -LiteralPath $javac) -or -not (Test-Path -LiteralPath $jarTool)) {
    throw "JDK tools not found under $jdk. Set JAVA_HOME to a JDK 25 installation."
}

if (-not $Check -and (Test-Path -LiteralPath $out)) {
    try {
        $probe = [System.IO.File]::Open($out, 'Open', 'ReadWrite', 'None')
        $probe.Close()
    } catch {
        throw 'Target jar is open by a running game. Close that instance before rebuilding.'
    }
}

Write-Host '== lang check =='
& (Join-Path $root 'tools\check_lang.ps1')
if ($LASTEXITCODE -ne 0) { throw 'language check failed' }

# MCA composites face overlays with alpha blending. Semi-transparent face pixels
# can turn into pale patches on dark skin, so only alpha 0 or 255 is allowed.
Write-Host '== face alpha check =='
Add-Type -AssemblyName System.Drawing
$faceRoot = Join-Path $root 'src\main\resources\assets\mca-age\skins\face'
$faceFiles = @(Get-ChildItem -LiteralPath $faceRoot -Recurse -Filter *.png -File)
if ($faceFiles.Count -eq 0) { throw "face alpha check: no PNG under $faceRoot" }
$badFaces = [System.Collections.Generic.List[string]]::new()
foreach ($file in $faceFiles) {
    $bmp = [System.Drawing.Bitmap]::FromFile($file.FullName)
    try {
        $semi = 0
        for ($x = 0; $x -lt $bmp.Width; $x++) {
            for ($y = 0; $y -lt $bmp.Height; $y++) {
                $a = $bmp.GetPixel($x, $y).A
                if ($a -ne 0 -and $a -ne 255) { $semi++ }
            }
        }
        if ($semi -gt 0) {
            $badFaces.Add(('{0}: {1} semi-transparent pixel(s)' -f $file.FullName.Substring($root.Length + 1), $semi))
        }
    } finally {
        $bmp.Dispose()
    }
}
if ($badFaces.Count -gt 0) {
    throw ("face alpha check failed:`n" + ($badFaces -join "`n"))
}
Write-Host ("FACE ALPHA OK: {0} file(s), alpha 0/255 only" -f $faceFiles.Count)

Write-Host '== classpath =='
$python = if (Get-Command python.exe -ErrorAction SilentlyContinue) { 'python.exe' } else { 'python' }
& $python (Join-Path $root 'tools\make_cp.py')
if ($LASTEXITCODE -ne 0) { throw 'make_cp.py failed' }
$cp = (Get-Content -LiteralPath (Join-Path $root 'build\build-cp.txt') -Raw -Encoding utf8).Trim()

$classes = if ($Check) {
    Join-Path $root 'build\check-classes'
} else {
    Join-Path $root 'build\classes'
}
if (Test-Path -LiteralPath $classes) { Remove-Item -LiteralPath $classes -Recurse -Force }
New-Item -ItemType Directory -Force -Path $classes | Out-Null

$sources = Get-ChildItem -LiteralPath (Join-Path $root 'src\main\java') -Recurse -Filter *.java |
    Select-Object -ExpandProperty FullName

if ($Check) {
    Write-Host '== javac -Xlint:all =='
    & $javac -encoding UTF-8 -proc:none -Xlint:all -d $classes -cp $cp $sources
    if ($LASTEXITCODE -ne 0) { throw "javac check failed with exit code $LASTEXITCODE" }
    Write-Host 'CHECK OK: compilation clean, no jar produced.'
    exit 0
}

Write-Host '== javac =='
& $javac -encoding UTF-8 -proc:none -nowarn -d $classes -cp $cp $sources
if ($LASTEXITCODE -ne 0) { throw "javac failed with exit code $LASTEXITCODE" }

Write-Host '== resources =='
Copy-Item -Path (Join-Path $root 'src\main\resources\*') -Destination $classes -Recurse -Force

Write-Host '== jar =='
if (Test-Path -LiteralPath $out) { Remove-Item -LiteralPath $out -Force }
& $jarTool --create --file $out -C $classes .
if ($LASTEXITCODE -ne 0) { throw "jar failed with exit code $LASTEXITCODE" }

$item = Get-Item -LiteralPath $out
Write-Host ("built: {0} ({1:N1} KB)" -f $item.FullName, ($item.Length / 1KB))