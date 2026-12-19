# Verifies that every mca-age locale carries the same keys and that every literal
# "mcaage.*" key used in Java exists in the language files.
# Exit code 0 = clean, 1 = missing keys or unreadable files. English output on purpose so the
# build console stays readable on a GBK code page.

$ErrorActionPreference = 'Stop'

$root    = Split-Path -Parent $PSScriptRoot
$langDir = Join-Path $root 'src\main\resources\assets\mca-age\lang'
$locales = @('zh_cn', 'zh_hk', 'zh_tw', 'en_us')
$errors  = New-Object System.Collections.Generic.List[string]
$sets    = @{}
$values  = @{}

function Get-Placeholders([string] $text) {
    $found = @()
    foreach ($match in [regex]::Matches($text, '%%|%(?:\d+\$)?[sdf]')) {
        if ($match.Value -ne '%%') {
            $found += $match.Value
        }
    }
    return $found
}

foreach ($locale in $locales) {
    $path = Join-Path $langDir ($locale + '.json')
    if (-not (Test-Path -LiteralPath $path)) {
        $errors.Add("missing language file: $locale.json")
        continue
    }
    try {
        $json = Get-Content -LiteralPath $path -Raw -Encoding utf8 | ConvertFrom-Json
        $sets[$locale] = @($json.PSObject.Properties.Name)
        $values[$locale] = $json
    } catch {
        $errors.Add("cannot parse $locale.json: $($_.Exception.Message)")
    }
}

if ($sets.ContainsKey('zh_cn')) {
    $reference = $sets['zh_cn']
    foreach ($locale in $locales) {
        if (-not $sets.ContainsKey($locale)) { continue }
        $keys = $sets[$locale]
        foreach ($key in $reference) {
            if ($keys -notcontains $key) {
                $errors.Add("$locale.json missing key: $key")
                continue
            }
            $refText = [string] $values['zh_cn'].PSObject.Properties[$key].Value
            $text = [string] $values[$locale].PSObject.Properties[$key].Value
            $expected = @(Get-Placeholders $refText)
            $actual = @(Get-Placeholders $text)
            if ($expected.Count -ne $actual.Count) {
                $errors.Add("$locale.json placeholder mismatch: $key (expected $($expected.Count), got $($actual.Count))")
            }
        }
    }
} else {
    $errors.Add('zh_cn.json is required as the reference locale')
}

$allKeys = @()
foreach ($locale in $sets.Keys) { $allKeys += $sets[$locale] }
$allKeys = @($allKeys | Sort-Object -Unique)

$javaFiles = Get-ChildItem -LiteralPath (Join-Path $root 'src\main\java') -Recurse -Filter *.java
$literals = @()
foreach ($file in $javaFiles) {
    $matches = Select-String -LiteralPath $file.FullName -Pattern '"mcaage\.[A-Za-z0-9_.]+"' -AllMatches
    foreach ($match in $matches) {
        foreach ($value in $match.Matches) {
            $literals += $value.Value.Trim('"')
        }
    }
}
$literals = @($literals | Sort-Object -Unique)

foreach ($key in $literals) {
    if ($allKeys -contains $key) { continue }
    if ($key.EndsWith('.')) { continue }          # prefix used with a suffix at runtime
    $family = @($allKeys | Where-Object { $_ -like ($key + '*') })
    if ($family.Count -gt 0) { continue }          # e.g. mcaage.baby.state + 1..3
    $errors.Add("Java uses a key that no locale defines: $key")
}

if ($sets.ContainsKey('zh_cn')) {
    Write-Host ("LANG CHECK: {0} keys x {1} locales" -f $sets['zh_cn'].Count, $sets.Count)
}
if ($errors.Count -gt 0) {
    foreach ($error in $errors) { Write-Host ("LANG ERROR: " + $error) }
    exit 1
}
Write-Host 'LANG CHECK OK'
exit 0
