<#
.SYNOPSIS
    Checks every mixin in this project against the mapped Minecraft jar.

.DESCRIPTION
    A lot of the mixins use `require = 0`, which means a stale method name is
    silently skipped at runtime instead of crashing. This script resolves the
    target class of each @Mixin, collects every member a mixin injects into or
    shadows, and uses javap to confirm that the member actually exists in the
    mapped jar of the selected Minecraft version.

    Members declared by the mixin itself are ignored: those are the injected
    handlers (`mvp$...`), the accessors and the `@Shadow` fields, and they are
    never expected to exist in Minecraft.

    It also counts the `require = 0` occurrences per file, because every one
    of them is code that can stop working without any log entry.

.PARAMETER Version
    Minecraft version folder to audit against: 1.19.4, 1.20 or 1.20.1.

.PARAMETER Source
    Source root. Defaults to src/main/java next to this script.

.PARAMETER Jar
    Explicit path to a mapped Minecraft jar, overriding the look-up.

.EXAMPLE
    ./mixin-audit.ps1
    ./mixin-audit.ps1 -Version 1.20.1
#>
[CmdletBinding()]
param(
    [string]$Version = '1.19.4',
    [string]$Source,
    [string]$Jar
)

$ErrorActionPreference = 'Stop'
$projectRoot = Resolve-Path (Join-Path $PSScriptRoot '..')
if (-not $Source) { $Source = Join-Path $projectRoot 'src\main\java' }
if (-not (Test-Path $Source)) { throw "Source folder not found: $Source" }

if (-not $Jar) {
    $cacheRoot = Join-Path $projectRoot '.gradle\loom-cache\minecraftMaven'
    $candidate = Get-ChildItem -Recurse -File $cacheRoot -Filter "*-$Version-net.fabricmc*-v2.jar" -ErrorAction SilentlyContinue |
        Select-Object -First 1
    if (-not $candidate) {
        throw "No mapped Minecraft jar for $Version under $cacheRoot. Run a Gradle build for that version first."
    }
    $Jar = $candidate.FullName
}

if (-not (Get-Command javap -ErrorAction SilentlyContinue)) {
    throw 'javap is not on PATH. Add a JDK 17 bin folder to PATH.'
}

Write-Host "Auditing mixins against: $Jar" -ForegroundColor Cyan
Write-Host "Source root: $Source" -ForegroundColor DarkGray
Write-Host ''

$javapCache = @{}
function Get-ClassMembers([string]$className) {
    if (-not $javapCache.ContainsKey($className)) {
        $output = & javap -p -classpath $Jar $className 2>&1 | Out-String
        if ($output -match 'Error:' -or $output -match 'class not found') {
            # Nested classes use $ in the binary name; try that before giving up.
            $candidate = $className
            $resolved = $null
            while ($true) {
                $dot = $candidate.LastIndexOf('.')
                if ($dot -lt 0) { break }
                $candidate = $candidate.Substring(0, $dot) + '$' + $candidate.Substring($dot + 1)
                $retry = & javap -p -classpath $Jar $candidate 2>&1 | Out-String
                if ($retry -notmatch 'Error:' -and $retry -notmatch 'class not found') {
                    $resolved = $retry
                    break
                }
            }
            $output = $resolved
        }
        $javapCache[$className] = $output
    }
    return $javapCache[$className]
}

function Resolve-TargetCandidates([string]$declared, $imports, $wildcards) {
    if ($declared -match '^(net|com|org|java|io|it|dev)\.') {
        return , @($declared)
    }
    $first = ($declared -split '\.')[0]
    $nested = $declared -replace '\.', '$'
    $candidates = New-Object System.Collections.Generic.List[string]
    if ($imports.ContainsKey($first)) {
        $rest = if ($declared.Length -gt $first.Length) { $declared.Substring($first.Length) -replace '\.', '$' } else { '' }
        $candidates.Add($imports[$first] + $rest)
    }
    foreach ($pkg in $wildcards) {
        $candidates.Add($pkg + '.' + $nested)
    }
    if ($candidates.Count -eq 0) {
        $candidates.Add(($declared -replace '\.', '$'))
    }
    return , $candidates.ToArray()
}

function Test-MemberExists([string]$members, [string]$name, [string]$kind) {
    if ([string]::IsNullOrEmpty($members)) { return $false }
    if ($kind -eq 'field') {
        return [regex]::IsMatch($members, '\b' + [regex]::Escape($name) + '\s*;')
    }
    return [regex]::IsMatch($members, '\b' + [regex]::Escape($name) + '\s*\(')
}

$files = Get-ChildItem -Recurse -File $Source -Filter *.java |
    Where-Object { (Select-String -Path $_.FullName -Pattern '@Mixin\s*\(' -Quiet) }

$results = New-Object System.Collections.Generic.List[object]
$missingTotal = 0
$checkedTotal = 0

foreach ($file in $files) {
    $text = Get-Content -Raw $file.FullName

    $imports = @{}
    foreach ($m in [regex]::Matches($text, '(?m)^\s*import\s+(?:static\s+)?([\w.]+)\.([A-Za-z_$][\w$]*)\s*;')) {
        $imports[$m.Groups[2].Value] = $m.Groups[1].Value + '.' + $m.Groups[2].Value
    }

    $wildcards = New-Object System.Collections.Generic.List[string]
    foreach ($m in [regex]::Matches($text, '(?m)^\s*import\s+([\w.]+)\.\*\s*;')) {
        $wildcards.Add($m.Groups[1].Value)
    }

    # Anything declared in this file is a handler/shadow/helper, not a MC member.
    $declared = New-Object System.Collections.Generic.HashSet[string]
    foreach ($m in [regex]::Matches($text, '(?m)^\s*(?:public|private|protected)\s+[^;{}]*?\b([A-Za-z_$][\w$]*)\s*\(')) {
        [void]$declared.Add($m.Groups[1].Value)
    }
    foreach ($m in [regex]::Matches($text, '(?m)^\s*(?:public|private|protected)\s+[^;{}]*?\b([A-Za-z_$][\w$]*)\s*(?:=|;)')) {
        [void]$declared.Add($m.Groups[1].Value)
    }

    $checks = New-Object System.Collections.Generic.List[object]

    # Targets declared on the mixin itself: @Mixin(WorldRenderer.class)
    $decl = [regex]::Match($text, '@Mixin\s*\(\s*(?:value\s*=\s*)?([\w.$]+)\.class')
    if ($decl.Success) {
        $owners = Resolve-TargetCandidates $decl.Groups[1].Value $imports $wildcards

        foreach ($m in [regex]::Matches($text, '\bmethod\s*=\s*"([^"]+)"')) {
            $checks.Add([pscustomobject]@{
                    Owners = $owners
                    Name   = $m.Groups[1].Value.Split('(')[0]
                    Kind   = 'method'
                })
        }

        # Owners named inside a target descriptor: Lnet/minecraft/...;renderLayer(...)
        foreach ($m in [regex]::Matches($text, 'target\s*=\s*"([^"]+)"')) {
            foreach ($d in [regex]::Matches($m.Groups[1].Value, 'L([\w/$]+);([A-Za-z_$][\w$]*)\(')) {
                $checks.Add([pscustomobject]@{
                        Owners = @($d.Groups[1].Value -replace '/', '.')
                        Name   = $d.Groups[2].Value
                        Kind   = 'method'
                    })
            }
            # Field descriptors: Lnet/minecraft/...;noCullingBlockEntities:Ljava/util/Set;
            foreach ($d in [regex]::Matches($m.Groups[1].Value, 'L([\w/$]+);([A-Za-z_$][\w$]*):')) {
                $checks.Add([pscustomobject]@{
                        Owners = @($d.Groups[1].Value -replace '/', '.')
                        Name   = $d.Groups[2].Value
                        Kind   = 'field'
                    })
            }
        }
    }

    # @Shadow members must exist with the same name, otherwise the mixin fails to apply.
    foreach ($m in [regex]::Matches($text, '@Shadow[\s\S]{0,200}?[\w<>\[\]]+\s+([A-Za-z_$][\w$]*)\s*\(')) {
        if ($decl.Success) {
            $checks.Add([pscustomobject]@{
                    Owners = (Resolve-TargetCandidates $decl.Groups[1].Value $imports $wildcards)
                    Name   = $m.Groups[1].Value
                    Kind   = 'method'
                })
        }
    }

    # Shadowed fields are checked by name as well. A wrong field name is a
    # mixin application error, i.e. a crash at startup rather than a silently
    # skipped hook, so it is worth catching at build time too.
    foreach ($m in [regex]::Matches($text, '@Shadow(?:\s+@\w+(?:\([^)]*\))?)*\s+(?:(?:private|protected|public)\s+)?(?:final\s+)?[\w<>\[\].]+\s+([A-Za-z_$][\w$]*)\s*;')) {
        if ($decl.Success) {
            $checks.Add([pscustomobject]@{
                    Owners = (Resolve-TargetCandidates $decl.Groups[1].Value $imports $wildcards)
                    Name   = $m.Groups[1].Value
                    Kind   = 'field'
                })
        }
    }

    $kept = New-Object System.Collections.Generic.List[object]
    foreach ($check in $checks) {
        # Constructors and static initialisers are valid targets but javap prints
        # them as `Class()` / `static {}`, so they cannot be name-matched.
        if ($check.Name -match '^<(init|clinit)>$') { continue }
        # Declared methods are handlers/accessors. Fields are different: a
        # @Shadow field declaration looks exactly like a normal declaration, so
        # the declared-set would swallow the very name we want to verify.
        if ($check.Kind -ne 'field' -and $declared.Contains($check.Name)) { continue }
        $check | Add-Member -NotePropertyName Key -NotePropertyValue (($check.Owners -join '|') + '#' + $check.Name + '#' + $check.Kind) -Force
        $kept.Add($check)
    }

    $requireZero = ([regex]::Matches($text, 'require\s*=\s*0')).Count
    $unique = @($kept | Sort-Object -Property Key -Unique)
    if ($unique.Count -eq 0) {
        if ($requireZero -gt 0) {
            $results.Add([pscustomobject]@{
                    File = $file.Name; Checked = 0; Missing = 0; RequireZero = $requireZero; Notes = ''
                })
        }
        continue
    }

    $missing = New-Object System.Collections.Generic.List[string]
    foreach ($check in $unique) {
        $members = $null
        $ownerUsed = $check.Owners[0]
        foreach ($candidate in $check.Owners) {
            $probe = Get-ClassMembers $candidate
            if ($null -ne $probe) {
                $members = $probe
                $ownerUsed = $candidate
                break
            }
        }
        if ($null -eq $members) {
            $missing.Add("$($check.Owners[0]).$($check.Name) [class not found]")
            continue
        }
        if (-not (Test-MemberExists $members $check.Name $check.Kind)) {
            $missing.Add("$ownerUsed.$($check.Name)")
        }
    }

    $checkedTotal += $unique.Count
    $missingTotal += $missing.Count
    $results.Add([pscustomobject]@{
            File        = $file.Name
            Checked     = $unique.Count
            Missing     = $missing.Count
            RequireZero = $requireZero
            Notes       = ($missing -join '; ')
        })
}

$results | Sort-Object Missing -Descending |
    Format-Table -AutoSize -Wrap File, Checked, Missing, RequireZero, Notes

Write-Host ''
Write-Host "Checked $checkedTotal targets, missing: $missingTotal" -ForegroundColor $(if ($missingTotal -gt 0) { 'Red' } else { 'Green' })

$silent = ($results | Measure-Object -Property RequireZero -Sum).Sum
Write-Host "Targets that survive a failure silently (require = 0): $silent" -ForegroundColor Yellow

if ($missingTotal -gt 0) { exit 1 }
