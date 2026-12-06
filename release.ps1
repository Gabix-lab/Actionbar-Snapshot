<#
.SYNOPSIS
    Egy paranccsal commitol, buildel es kiad egy uj MVP verziot.

.DESCRIPTION
    A szkript a teljes kiadasi folyamatot vegigviszi:
      1. elofeltetelek ellenorzese (git, gh, JDK, branch, szinkron, tag)
      2. a fuggoben levo valtozasok commitolasa
      3. verziemeles a gradle.properties-ben
      4. az univerzalis JAR buildelese es ellenorzese
      5. tag, push es GitHub release

    Hiba eseten a szkript visszaallithato allapotot hagy maga utan:
    buildhibanal visszairja a korabbi verziot es a fajlt, elutasitott
    pushnal visszabontja a commitot es torli a taget, release-hibanal
    pedig kiirja a befejezo parancsot. Igy ugyanaz a parancs ujra
    futtathato.

.PARAMETER Version
    A kiadando verzio, pl. 1.0.50. Ha kihagyod, a patch szamot eggyel
    emeli (1.0.49 -> 1.0.50), elorelease-bol (1.0.50-beta.1) pedig a
    vegso verziot csinalja.

.PARAMETER Message
    A fuggoben levo valtozasok commit-uzenete. Ha kihagyod, a szkript
    maga general uzenetet a valtozott fajlokbol.

.PARAMETER Notes
    Egyedi release jegyzet. Ha kihagyod, a szkript az utolso tag ota
    tortent commitekbol allitja ossze.

.PARAMETER NotesFile
    Fajl, amibol a release jegyzet jon (a -Notes helyett).

.PARAMETER Prerelease
    Elorelease-kent publikál (nem lesz Latest).

.PARAMETER DryRun
    Csak kiirja a tervet; nem commitol, nem buildel, nem pushol.

.PARAMETER Ask
    Megerositest ker a kiadás elott. Alapertelmezesben a folyamat
    kerdes nelkul vegigmegy.

.PARAMETER Force
    Nem kerdez ra a main branch-re es a verzio nagysagara.

.PARAMETER Repository
    A GitHub repo owner/name formaban. Alapertelmezes: Gabix-lab/Actionbar-Snapshot.

.EXAMPLE
    .\release.ps1
    Automatikus patch-emeles, minden fuggoben levo valtozas commitolva.

.EXAMPLE
    .\release.ps1 -Version 1.1.0 -Message "feat(recording): gif export"

.EXAMPLE
    .\release.ps1 -DryRun
    Megmutatja, mi tortenne, de semmihez nem nyul.
#>
[CmdletBinding()]
param(
    [string]$Version,
    [string]$Message,
    [string]$Notes,
    [string]$NotesFile,
    [switch]$Prerelease,
    [switch]$DryRun,
    [switch]$Ask,
    [switch]$Force,
    [string]$Repository
)

$ErrorActionPreference = 'Stop'

# A native parancsok hibas kilepese ne valtson kivetelt: a szkript maga
# ellenorzi a $LASTEXITCODE-ot, hogy ertheto uzenetet tudjon adni.
if (Get-Variable -Name PSNativeCommandUseErrorActionPreference -ErrorAction SilentlyContinue) {
    $PSNativeCommandUseErrorActionPreference = $false
}

$Repo          = if ($Repository) { $Repository } else { 'Gabix-lab/Actionbar-Snapshot' }
$MainBranch    = 'main'
$GradleProps   = 'gradle.properties'
$GradleWrapper = '.\gradlew.bat'
$Utf8NoBom     = New-Object System.Text.UTF8Encoding($false)

# ---------------------------------------------------------------- kimenet ---

function Write-Step {
    param([string]$Text)
    Write-Host ''
    Write-Host "== $Text" -ForegroundColor Cyan
}

function Write-Info { param([string]$Text) Write-Host "   $Text" -ForegroundColor Gray }
function Write-Ok   { param([string]$Text) Write-Host "   OK   $Text" -ForegroundColor Green }
function Write-Warn { param([string]$Text) Write-Host "   !    $Text" -ForegroundColor Yellow }

function Stop-Release {
    param([string]$Text, [string[]]$Hints = @())

    Write-Host ''
    Write-Host "HIBA: $Text" -ForegroundColor Red
    foreach ($hint in $Hints) { Write-Host "      $hint" -ForegroundColor Yellow }
    Write-Host ''
    exit 1
}

# Kitakarja a kimenetet, csak a sikeresseget adja vissza.
function Test-Native {
    param([scriptblock]$Block)
    & $Block *> $null
    return ($LASTEXITCODE -eq 0)
}

# Native parancs utan megszakitja a folyamatot, ha az hibaval tert vissza.
function Assert-Exit {
    param([string]$What)
    if ($LASTEXITCODE -ne 0) {
        Stop-Release "$What (exit code $LASTEXITCODE)"
    }
}

function Get-CoreVersion {
    param([string]$Text)
    if ($Text -match '^(\d+)\.(\d+)\.(\d+)') {
        return [version]('{0}.{1}.{2}' -f $Matches[1], $Matches[2], $Matches[3])
    }
    return $null
}

# ------------------------------------------------------------ elofeltetelek ---

Write-Step '1/9 Elofeltetelek ellenorzese'

if (-not (Test-Path $GradleProps)) {
    Stop-Release "$GradleProps nem talalhato a jelenlegi mappaban." @(
        "Futtasd a projekt gyokerebol: cd 'C:\Users\User\IdeaProjects\Actionbar Snapshot'")
}

if (-not (Test-Path $GradleWrapper)) {
    Stop-Release "$GradleWrapper nem talalhato. Serult vagy hianyzo Gradle wrapper."
}

$insideRepo = (& git rev-parse --is-inside-work-tree 2>$null | Out-String).Trim()
if ($LASTEXITCODE -ne 0 -or $insideRepo -ne 'true') {
    Stop-Release 'A jelenlegi mappa nem git repository.'
}
Write-Ok 'git repository'

if (-not (Get-Command gh -ErrorAction SilentlyContinue)) {
    Stop-Release 'A gh CLI nincs telepitve.' @('winget install --id GitHub.cli')
}
if (-not (Test-Native { & gh auth status })) {
    Stop-Release 'A gh CLI nincs bejelentkezve.' @('gh auth login')
}
Write-Ok 'gh bejelentkezve'

$gitUser  = (& git config user.name  | Out-String).Trim()
$gitEmail = (& git config user.email | Out-String).Trim()
if (-not $gitUser -or -not $gitEmail) {
    Stop-Release 'Nincs beallitva a git nev/email.' @(
        'git config user.name "Gabix-lab"',
        'git config user.email "czinkoczkimarcian1@gmail.com"')
}
Write-Ok "git felhasznalo: $gitUser <$gitEmail>"

# JDK: a JAVA_HOME-ot hasznalja, ha ervenyes; kulonben 17-est keres.
$javaHome = $null
if ($env:JAVA_HOME) {
    $candidate = $env:JAVA_HOME.TrimEnd('\')
    if (Test-Path (Join-Path $candidate 'bin\java.exe')) {
        $javaHome = $candidate
    } else {
        Write-Warn "A JAVA_HOME ervenytelen, keresek masik JDK-t: $candidate"
    }
}
if (-not $javaHome) {
    $roots = @(
        'C:\Program Files\Eclipse Adoptium',
        'C:\Program Files\Java',
        'C:\Program Files\Microsoft',
        'C:\Program Files\Zulu'
    )
    $installs = foreach ($root in $roots) {
        if (Test-Path $root) {
            Get-ChildItem $root -Directory -ErrorAction SilentlyContinue |
                Where-Object { Test-Path (Join-Path $_.FullName 'bin\java.exe') }
        }
    }
    $pick = $installs | Where-Object { $_.Name -match 'jdk-?17' } | Select-Object -First 1
    if (-not $pick) { $pick = $installs | Select-Object -First 1 }
    if ($pick) { $javaHome = $pick.FullName }
}
if (-not $javaHome) {
    Stop-Release 'Nem talalhato JDK 17.' @(
        'Allitsd be: $env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-17.0.21.9-hotspot"')
}
$env:JAVA_HOME = $javaHome
$env:Path = (Join-Path $javaHome 'bin') + ';' + $env:Path
Write-Ok "JDK: $javaHome"

$branch = (& git rev-parse --abbrev-ref HEAD | Out-String).Trim()
if ($branch -ne $MainBranch -and -not $Force) {
    Stop-Release "Nem a(z) $MainBranch branch-en vagy, hanem: $branch" @(
        "git switch $MainBranch",
        'vagy hasznald a -Force kapcsolot, ha tenyleg innen adod ki')
}
Write-Ok "branch: $branch"

$originUrl = (& git remote get-url origin 2>$null | Out-String).Trim()
if ($LASTEXITCODE -ne 0 -or -not $originUrl) {
    Stop-Release 'Nincs origin remote beallitva.'
}
if ($originUrl -notmatch [regex]::Escape($Repo)) {
    Write-Warn "Az origin nem a $Repo repo: $originUrl"
} else {
    Write-Ok "origin: $originUrl"
}

# ------------------------------------------------------------------ verzio ---

Write-Step '2/9 Verzio meghatarozasa'

$propsPath = (Resolve-Path $GradleProps).Path
$propsText = [IO.File]::ReadAllText($propsPath)
if ($propsText -notmatch '(?m)^\s*mod_version\s*=\s*(\S+)\s*$') {
    Stop-Release "Nincs mod_version a $GradleProps fajlban."
}
$currentVersion = $Matches[1]
$currentCore = Get-CoreVersion $currentVersion
if (-not $currentCore) {
    Stop-Release "Nem ertelmezheto a jelenlegi verzio: $currentVersion"
}

if (-not $Version) {
    if ($currentVersion -match '-') {
        $Version = '{0}.{1}.{2}' -f $currentCore.Major, $currentCore.Minor, $currentCore.Build
        Write-Info "Elorelease-bol vegso verziot csinalok: $currentVersion -> $Version"
    } else {
        $Version = '{0}.{1}.{2}' -f $currentCore.Major, $currentCore.Minor, ($currentCore.Build + 1)
        Write-Info "Automatikus verziemeles: $currentVersion -> $Version"
    }
}

if ($Version -notmatch '^\d+\.\d+\.\d+(-[a-zA-Z0-9.]+)?$') {
    Stop-Release "Rossz verzio formatum: $Version" @('Pelda: 1.0.50 vagy 1.1.0-beta.1')
}

$newCore = Get-CoreVersion $Version
if (-not $Force -and $newCore -le $currentCore) {
    Stop-Release "A(z) $Version nem nagyobb a jelenlegi verzional ($currentVersion)." @(
        'Valassz nagyobb verziot, vagy hasznald a -Force kapcsolot')
}

$isPrerelease = $Prerelease -or ($Version -match '-')
Write-Ok "kiadando verzio: $Version$(if ($isPrerelease) { ' (elorelease)' })"

$tagName = "v$Version"
$localTag = (& git tag -l $tagName | Out-String).Trim()
if ($localTag) {
    Stop-Release "A(z) $tagName tag mar letezik helyben." @(
        "Torles: git tag -d $tagName ; git push origin :refs/tags/$tagName",
        'vagy valassz uj verziot')
}
if (-not $DryRun) {
    & git fetch --tags --prune origin *> $null
    if ($LASTEXITCODE -ne 0) {
        Stop-Release "git fetch sikertelen (exit $LASTEXITCODE)." @(
            'Ellenorizd a halozatot es az origin remote-ot: git remote -v',
            'Semmi nem valtozott, a folyamat ujraindithato.')
    }
    $remoteTag = (& git tag -l $tagName | Out-String).Trim()
    if ($remoteTag) {
        Stop-Release "A(z) $tagName tag mar letezik a tavoli repoban." @('Valassz uj verziot.')
    }

    # Ha az origin elorebb jar, a push csak nem-fast-forward hibaval menne at.
    if (Test-Native { & git rev-parse --verify --quiet "origin/$branch" }) {
        $behind = [int]((& git rev-list --count "HEAD..origin/$branch" | Out-String).Trim())
        if ($behind -gt 0) {
            Stop-Release "A helyi $branch $behind committal le van maradva az origin/$branch mogott." @(
                'git pull --ff-only',
                'majd futtasd ujra a release-t')
        }
    }
}
Write-Ok "a(z) $tagName tag meg szabad"

# ------------------------------------------------------ fuggoben levo munka ---

Write-Step '3/9 Fuggoben levo valtozasok'

$statusLines = @(& git status --porcelain --untracked-files=normal)
$pending = @($statusLines | Where-Object {
    $_ -and $_ -notmatch '(^..|\s)gradle\.properties$'
})

if ($pending.Count -eq 0) {
    Write-Ok 'nincs commitolni valo valtozas'
} else {
    $changedFiles = @($pending | ForEach-Object { $_.Substring(3).Trim() })
    Write-Info "$($pending.Count) fajl valtozott:"
    $pending | ForEach-Object { Write-Host "     $_" -ForegroundColor DarkGray }

    if ($Message) {
        if ($Message -notmatch '\S') { Stop-Release 'A -Message ures.' }
        Write-Info "commit uzenet: $Message"
    } else {
        # Alapertelmezett uzenet: a valtozasok egy release-commitba kerulnek,
        # ezert a legfontosabb fajlnevek kerulnek bele.
        $names = @($changedFiles |
            ForEach-Object { Split-Path $_ -Leaf } |
            Select-Object -Unique -First 3)
        $Message = "chore(release): $tagName ($($names -join ', '))"
        Write-Info "automatikus commit uzenet: $Message"
        Write-Info 'egyedi uzenethez hasznald a -Message kapcsolot'
    }
}

# --------------------------------------------------------------- terv/ok ---

Write-Step '4/9 Terv'

$currentHead = (& git rev-parse --short HEAD | Out-String).Trim()
Write-Info "jelenlegi verzio : $currentVersion"
Write-Info "uj verzio        : $Version"
Write-Info "commit           : $(if ($pending.Count) { $Message } else { "Release $tagName" })"
Write-Info "tag              : $tagName"
Write-Info "branch           : $branch"
Write-Info "HEAD             : $currentHead"
if ($NotesFile) { Write-Info "release jegyzet  : $NotesFile" }
elseif ($Notes)  { Write-Info "release jegyzet  : egyedi szoveg" }
else             { Write-Info "release jegyzet  : automatikus az utolso tag ota" }

if ($DryRun) {
    Write-Host ''
    Write-Host 'DRY RUN: semmi nem valtozott, a folyamat itt megall.' -ForegroundColor Yellow
    exit 0
}

if ($Ask) {
    Write-Host ''
    try {
        $answer = Read-Host "Kiadom a(z) $Version verziot? (y/N)"
    } catch {
        Stop-Release 'Nem interaktiv a futtatas, igy nem lehet megerositest kerni.' @(
            "Hagyd el az -Ask kapcsolot: .\release.ps1 -Version $Version",
            'Vagy futtasd interaktiv PowerShell ablakban.')
    }
    if ($answer -notmatch '^(y|yes|i|igen)$') {
        Write-Host 'Megszakitva.' -ForegroundColor Yellow
        exit 1
    }
}

# ------------------------------------------------------- verzio + build ---

Write-Step '5/9 Verziemeles es build'

$bumpedText = [regex]::Replace(
    $propsText,
    '(?m)^(\s*mod_version\s*=\s*)[^\r\n]*',
    { param($m) $m.Groups[1].Value + $Version },
    1)
if ($bumpedText -notmatch ('(?m)^\s*mod_version\s*=\s*' + [regex]::Escape($Version) + '\s*$')) {
    Stop-Release 'A verziemeles nem sikerult a gradle.properties-ben.'
}
[IO.File]::WriteAllText($propsPath, $bumpedText, $Utf8NoBom)
Write-Ok "$GradleProps -> mod_version = $Version"

$buildLog = Join-Path $env:TEMP 'mvp-release-build.log'
Write-Info 'gradle clean universalBuild futtatasa...'
& $GradleWrapper clean universalBuild --no-daemon *> $buildLog
$buildExit = $LASTEXITCODE

if ($buildExit -ne 0) {
    [IO.File]::WriteAllText($propsPath, $propsText, $Utf8NoBom)
    Write-Host ''
    Write-Host '--- a build utolso sorai ---' -ForegroundColor DarkGray
    Get-Content $buildLog -Tail 40 -ErrorAction SilentlyContinue |
        ForEach-Object { Write-Host "   $_" -ForegroundColor DarkGray }
    Stop-Release "A build sikertelen (exit $buildExit). A verzio visszaallitva." @(
        "Teljes log: $buildLog",
        'A valtozasok commitolatlanok maradtak.')
}
Write-Ok 'build sikeres'

$jar = Get-ChildItem 'build/libs' -Filter ('*-{0}-universal.jar' -f $Version) -ErrorAction SilentlyContinue |
       Sort-Object LastWriteTime -Descending |
       Select-Object -First 1

if (-not $jar) {
    [IO.File]::WriteAllText($propsPath, $propsText, $Utf8NoBom)
    $found = @(Get-ChildItem 'build/libs' -Filter '*.jar' -ErrorAction SilentlyContinue |
               Select-Object -ExpandProperty Name)
    Stop-Release "Nem talalhato a(z) *-$Version-universal.jar a build/libs mappaban. A verzio visszaallitva." @(
        "Talalt JAR-ok: $(if ($found) { $found -join ', ' } else { 'nincs' })")
}

Add-Type -AssemblyName System.IO.Compression.FileSystem
try {
    $zip = [IO.Compression.ZipFile]::OpenRead($jar.FullName)
    $modEntry = $zip.Entries | Where-Object { $_.FullName -eq 'fabric.mod.json' } | Select-Object -First 1
    if (-not $modEntry) {
        Stop-Release "A JAR-ban nincs fabric.mod.json: $($jar.Name)"
    }
    $reader = New-Object IO.StreamReader($modEntry.Open())
    $modJson = $reader.ReadToEnd()
    $reader.Close()
    if ($modJson -notmatch ('"version"\s*:\s*"' + [regex]::Escape($Version) + '"')) {
        Stop-Release "A JAR fabric.mod.json verzioja nem $Version."
    }
    $entryCount = $zip.Entries.Count
} finally {
    if ($zip) { $zip.Dispose() }
}

$jarKb = [math]::Round($jar.Length / 1KB)
Write-Ok "JAR: $($jar.Name) ($jarKb KB, $entryCount bejegyzes)"

# ---------------------------------------------------------------- commit ---

Write-Step '6/9 Commit'

& git add -A
Assert-Exit 'git add sikertelen'

$staged = (& git diff --cached --name-only | Out-String).Trim()
if (-not $staged) {
    Write-Warn 'nincs stage-elt valtozas, commit kihagyva'
} else {
    $commitMessage = if ($Message) { $Message } else { "Release $tagName" }
    & git commit -q -m $commitMessage
    Assert-Exit 'git commit sikertelen'
    $commitCreated = $true
    Write-Ok "commit kesz: $((& git rev-parse --short HEAD | Out-String).Trim())"
}

# ------------------------------------------------------------ jegyzet ---

Write-Step '7/9 Release jegyzet'

if ($NotesFile) {
    if (-not (Test-Path $NotesFile)) {
        Stop-Release "A jegyzet fajl nem talalhato: $NotesFile"
    }
    $releaseNotes = ([IO.File]::ReadAllText((Resolve-Path $NotesFile).Path)).Trim()
} elseif ($Notes) {
    $releaseNotes = $Notes.Trim()
} else {
    $previousTag = (& git describe --tags --abbrev=0 'HEAD^' 2>$null | Out-String).Trim()
    $autoLines = @()
    if ($previousTag -and (Test-Native { & git rev-parse --verify --quiet "$previousTag" })) {
        $autoLines = @(& git log --no-merges --pretty=format:'- %s' "$previousTag..HEAD")
        Write-Info "valtozasok: $previousTag..HEAD"
    } else {
        $autoLines = @(& git log --no-merges --pretty=format:'- %s' -n 20 HEAD)
        Write-Info 'nincs korabbi tag, az utolso 20 commitbol'
    }
    $autoLines = @($autoLines | Where-Object { $_ -and $_ -notmatch '^- Release v' })
    if ($autoLines.Count -eq 0) {
        $autoLines = @('- Karbantartasi kiadas')
    }

    $releaseNotes = (@(
        "MVP v$Version - Minecraft 1.19.4 / 1.20 / 1.20.1",
        '',
        '**Valtozasok**',
        ($autoLines -join "`n"),
        '',
        '**Telepites**',
        'Fabric Loader 0.14+ es Fabric API szukseges. Dobd a mods mappaba:',
        $jar.Name
    ) -join "`n")
}

if (-not $releaseNotes) {
    Stop-Release 'A release jegyzet ures lett.'
}

# Egyszer mindig kiirjuk, hogy lathato legyen, mi megy fel a GitHubra.
Write-Info "jegyzet hossza: $($releaseNotes.Length) karakter"
if ($releaseNotes.Length -lt 2000) {
    Write-Host ''
    $releaseNotes -split "`n" | ForEach-Object { Write-Host "   $_" -ForegroundColor DarkGray }
    Write-Host ''
}

$notesPath = Join-Path $env:TEMP "mvp-release-notes-$Version.md"
[IO.File]::WriteAllText($notesPath, $releaseNotes, $Utf8NoBom)

# -------------------------------------------------------- tag es push ---

Write-Step '8/9 Tag es push'

$tagPushed = $false

& git tag -a $tagName -m "Release $tagName"
Assert-Exit "git tag $tagName sikertelen"
Write-Ok "tag kesz: $tagName"

& git push origin "HEAD:$branch" *> $null
if ($LASTEXITCODE -ne 0) {
    # Semmi nem ment fel: a commitot visszabontjuk, a taget toroljuk, a
    # verzioSzamot visszaallitjuk, igy a kovetkezo futtatas tiszta allapotbol
    # indul es ugyanazt a verziot kiadhatja.
    & git tag -d $tagName *> $null
    & git reset --soft HEAD~1 *> $null
    & git restore --staged $GradleProps *> $null
    [IO.File]::WriteAllText($propsPath, $propsText, $Utf8NoBom)
    Stop-Release 'A push sikertelen; a commit es a tag visszabontva.' @(
        'Ellenorizd a halozatot es a jogosultsagot, majd futtasd ujra ugyanezt a parancsot.')
}
Write-Ok "branch push kesz: $branch"

& git push origin $tagName *> $null
if ($LASTEXITCODE -ne 0) {
    Stop-Release 'A commit fent van, de a tag push sikertelen.' @(
        "Befejezes: git push origin $tagName",
        "majd hozd letre a release-t a $tagName tagre")
}
$tagPushed = $true
Write-Ok "tag push kesz: $tagName"

# ------------------------------------------------------- github release ---

Write-Step '9/9 GitHub release'

$releaseArgs = @(
    'release', 'create', $tagName, $jar.FullName,
    '--repo', $Repo,
    '--title', $tagName,
    '--notes-file', $notesPath,
    '--target', $branch
)
if ($isPrerelease) {
    $releaseArgs += '--prerelease'
} else {
    $releaseArgs += '--latest'
}

& gh @releaseArgs
if ($LASTEXITCODE -ne 0) {
    Stop-Release 'A GitHub release nem jott letre, de a tag es a commit mar fent van.' @(
        "Befejezes kezzel: gh release create $tagName `"$($jar.FullName)`" --repo $Repo --title $tagName --notes-file `"$notesPath`"",
        'VAGY a GitHub felületen hozd letre a release-t a mar meglevo tagre.')
}

$releaseUrl = "https://github.com/$Repo/releases/tag/$tagName"
Write-Ok "release publikalva: $releaseUrl"

if (-not $isPrerelease) {
    $latest = (& gh release view $tagName --repo $Repo --json tagName,isDraft,isPrerelease 2>$null | Out-String).Trim()
    if ($latest) { Write-Info "release allapot: $latest" }
}

Write-Host ''
Write-Host "KESZ: $tagName kiadva." -ForegroundColor Green
Write-Host "  Letoltes : https://github.com/$Repo/releases/latest" -ForegroundColor Cyan
Write-Host "  Release  : $releaseUrl" -ForegroundColor Cyan
Write-Host "  JAR      : $($jar.Name) ($jarKb KB)" -ForegroundColor Cyan
exit 0
