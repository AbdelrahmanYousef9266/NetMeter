<#
.SYNOPSIS
    Tagging guard: creates the release tag only on the docs-final merge commit of main (Release Strategy, "Release procedure").

.DESCRIPTION
    Lesson from v0.4.0 and v0.5.0: both were first tagged on the code merge instead of the docs-final merge.
    This script refuses to tag unless every check passes:
      1. the current branch is main;
      2. the working tree is clean (tracked and untracked files; ignored files do not count);
      3. local main equals main on origin (read with git ls-remote; a real run also runs git fetch first);
      4. HEAD's subject starts with "docs: V<major.minor> final" and ends with a pull request number "(#nn)";
      5. versionName in app/build.gradle.kts at HEAD equals -Version;
      6. versionCode at HEAD equals MAJOR x 10000 + MINOR x 100 + PATCH (Release Strategy, Versioning);
      7. CHANGELOG.md at HEAD has a "## [<Version>]" entry;
      8. the tag v<Version> exists neither locally nor on origin.
    With -DryRun it prints every check and what it would do, and changes nothing (no fetch, no tag, no push).
    Without -DryRun it creates the annotated tag "v<Version>" with the message "NetLucid <Version>: <Title>", pushes
    it to origin, and checks with git ls-remote that the peeled tag (^{}) equals HEAD: PASS or FAIL.

    Run it from inside the repository (any folder of it). Windows PowerShell 5.1 or later:
      powershell -ExecutionPolicy Bypass -File scripts\release\tag-release.ps1 -Version x.y.z -Title "<title>" [-DryRun]
    Keep this file pure ASCII: Windows PowerShell 5.1 reads a script without a BOM in the system code page.
    Exit codes: 0 = checks passed (dry run) or tag created and verified; 1 = refused; 2 = pushed but verification failed.

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File scripts\release\tag-release.ps1 -Version 0.6.0 -DryRun

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File scripts\release\tag-release.ps1 -Version 0.7.0 -Title "Detection engine and alert center"
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [ValidatePattern('^\d+\.\d+\.\d+$')]
    [string]$Version,

    # Release title for the tag message "NetLucid <Version>: <Title>" (NetMeter up to v0.95.0; NetLucid from v0.95.1, OD-013).
    # Required without -DryRun.
    [string]$Title,

    [switch]$DryRun
)

Set-StrictMode -Version Latest

# Runs git and returns its exit code and output lines. Stderr is merged as plain text: in Windows PowerShell 5.1 a
# native command's stderr would otherwise become an error record.
function Invoke-Git {
    param([Parameter(ValueFromRemainingArguments = $true)][string[]]$GitArgs)
    $ErrorActionPreference = 'Continue'
    $lines = & git @GitArgs 2>&1 | ForEach-Object { "$_" }
    [pscustomobject]@{ Code = $LASTEXITCODE; Lines = @($lines); Text = (@($lines) -join "`n").Trim() }
}

$results = New-Object System.Collections.Generic.List[object]
function Add-Check {
    param([string]$Name, [bool]$Pass, [string]$Detail)
    $results.Add([pscustomobject]@{ Name = $Name; Pass = $Pass; Detail = $Detail })
}

$top = Invoke-Git rev-parse --show-toplevel
if ($top.Code -ne 0) {
    Write-Host "REFUSED: not inside a Git repository ($($top.Text))." -ForegroundColor Red
    exit 1
}
Set-Location -LiteralPath $top.Text

$parts = $Version.Split('.') | ForEach-Object { [int]$_ }
$expectedCode = $parts[0] * 10000 + $parts[1] * 100 + $parts[2]
$majorMinor = "$($parts[0]).$($parts[1])"
$tag = "v$Version"

$mode = 'real run'
if ($DryRun) { $mode = 'dry run: nothing is changed' }
Write-Host "Tagging guard for $tag ($mode) in $($top.Text)"

# A real run refreshes the remote-tracking refs first; the comparison below uses ls-remote in both modes.
if (-not $DryRun) {
    $fetch = Invoke-Git fetch origin --prune
    Add-Check 'git fetch origin' ($fetch.Code -eq 0) $fetch.Text
}

# 1. Branch
$branch = (Invoke-Git rev-parse --abbrev-ref HEAD).Text
Add-Check 'Current branch is main' ($branch -eq 'main') "current branch: $branch"

# 2. Clean working tree
$status = Invoke-Git status --porcelain
$dirty = @($status.Lines | Where-Object { $_ -ne '' })
$cleanDetail = 'clean'
if ($dirty.Count -gt 0) { $cleanDetail = "$($dirty.Count) changed or untracked path(s), first: $($dirty[0])" }
Add-Check 'Working tree is clean' ($status.Code -eq 0 -and $dirty.Count -eq 0) $cleanDetail

# 3. Local main equals main on origin
$localMain = Invoke-Git rev-parse --verify --quiet refs/heads/main
$remoteMain = Invoke-Git ls-remote origin refs/heads/main
$remoteSha = ''
if ($remoteMain.Code -eq 0 -and $remoteMain.Text) { $remoteSha = ($remoteMain.Lines[0] -split '\s+')[0] }
$mainDetail = "local main $($localMain.Text), origin main $remoteSha"
if ($remoteMain.Code -ne 0) { $mainDetail = "git ls-remote failed: $($remoteMain.Text)" }
Add-Check 'Local main equals origin/main' ($localMain.Code -eq 0 -and $remoteSha -ne '' -and $localMain.Text -eq $remoteSha) $mainDetail

# 4. HEAD is the docs-final squash merge of this version
$head = (Invoke-Git rev-parse HEAD).Text
$subject = (Invoke-Git log -1 --format=%s HEAD).Text
$subjectPattern = '^docs: V' + [regex]::Escape($majorMinor) + ' final.*\(#\d+\)$'
Add-Check "HEAD is the docs-final merge (subject 'docs: V$majorMinor final ... (#nn)')" ($subject -match $subjectPattern) "HEAD $($head.Substring(0, 7)): $subject"

# 5, 6. Version in app/build.gradle.kts at HEAD
$gradle = Invoke-Git show HEAD:app/build.gradle.kts
$nameMatch = [regex]::Match($gradle.Text, 'versionName\s*=\s*"([^"]+)"')
$codeMatch = [regex]::Match($gradle.Text, 'versionCode\s*=\s*(\d+)')
$versionName = '(not found)'
if ($nameMatch.Success) { $versionName = $nameMatch.Groups[1].Value }
$versionCode = '(not found)'
if ($codeMatch.Success) { $versionCode = $codeMatch.Groups[1].Value }
Add-Check "versionName is $Version" ($versionName -eq $Version) "app/build.gradle.kts: versionName = $versionName"
Add-Check "versionCode is $expectedCode (MAJOR x 10000 + MINOR x 100 + PATCH)" ($versionCode -eq "$expectedCode") "app/build.gradle.kts: versionCode = $versionCode"

# 7. CHANGELOG entry at HEAD
$changelog = Invoke-Git show HEAD:CHANGELOG.md
$entry = @($changelog.Lines | Where-Object { $_ -match ('^## \[' + [regex]::Escape($Version) + '\]') })
$entryDetail = 'no "## [' + $Version + ']" heading'
if ($entry.Count -gt 0) { $entryDetail = $entry[0] }
Add-Check "CHANGELOG.md has a '## [$Version]' entry" ($changelog.Code -eq 0 -and $entry.Count -gt 0) $entryDetail

# 8. Tag does not exist yet
$localTag = Invoke-Git tag --list $tag
Add-Check "Tag $tag does not exist locally" ($localTag.Text -eq '') ("local: " + $(if ($localTag.Text) { 'exists' } else { 'none' }))
$remoteTag = Invoke-Git ls-remote --tags origin "refs/tags/$tag*"
$remoteTagDetail = 'origin: none'
if ($remoteTag.Code -ne 0) { $remoteTagDetail = "git ls-remote failed: $($remoteTag.Text)" }
elseif ($remoteTag.Text) { $remoteTagDetail = 'origin: exists (' + ($remoteTag.Lines -join '; ') + ')' }
Add-Check "Tag $tag does not exist on origin" ($remoteTag.Code -eq 0 -and $remoteTag.Text -eq '') $remoteTagDetail

# Title (real run only)
$message = "NetLucid ${Version}: $Title"
if (-not $Title) {
    $message = "NetLucid ${Version}: <Title>"
    if (-not $DryRun) { Add-Check 'Tag title given (-Title)' $false 'a real run needs -Title "<release title>"' }
}

# Report
$failed = @($results | Where-Object { -not $_.Pass })
foreach ($r in $results) {
    $mark = 'FAIL'
    $color = 'Red'
    if ($r.Pass) { $mark = 'ok  '; $color = 'Green' }
    Write-Host ("  [{0}] {1} -- {2}" -f $mark, $r.Name, $r.Detail) -ForegroundColor $color
}

if ($failed.Count -gt 0) {
    Write-Host ("REFUSED: {0} of {1} checks failed. No tag was created." -f $failed.Count, $results.Count) -ForegroundColor Red
    exit 1
}

if ($DryRun) {
    Write-Host "All $($results.Count) checks passed. A real run would:"
    Write-Host "  git tag -a $tag -m `"$message`" $head"
    Write-Host "  git push origin $tag"
    Write-Host "  git ls-remote --tags origin `"$tag*`"   (the ^{} line must equal $head)"
    exit 0
}

$create = Invoke-Git tag -a $tag -m $message $head
if ($create.Code -ne 0) {
    Write-Host "REFUSED: git tag failed: $($create.Text)" -ForegroundColor Red
    exit 1
}
Write-Host "Created $tag on ${head}: $message"

$push = Invoke-Git push origin $tag
if ($push.Code -ne 0) {
    Write-Host "FAIL: git push failed: $($push.Text). The local tag $tag exists; fix the cause and push it, or delete it with: git tag -d $tag" -ForegroundColor Red
    exit 2
}

$check = Invoke-Git ls-remote --tags origin "$tag*"
Write-Host $check.Text
$peeled = @($check.Lines | Where-Object { $_ -match ('\srefs/tags/' + [regex]::Escape($tag) + '\^\{\}$') })
$peeledSha = ''
if ($peeled.Count -eq 1) { $peeledSha = ($peeled[0] -split '\s+')[0] }
if ($peeledSha -eq $head) {
    Write-Host "PASS: origin $tag^{} = $head (HEAD of main, the docs-final merge)." -ForegroundColor Green
    exit 0
}
Write-Host "FAIL: origin $tag^{} = '$peeledSha', expected HEAD $head." -ForegroundColor Red
exit 2
