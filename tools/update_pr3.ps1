$ErrorActionPreference = "Stop"
$repo = "C:\Users\yhcho\Projects\Smartwatch"
$dl = "C:\Users\yhcho\Downloads\MCP-A-Windows"
$src = Join-Path $dl "sw-pr3"
if (Test-Path $src) { Remove-Item -Recurse -Force $src }
New-Item -ItemType Directory -Force -Path $src | Out-Null
tar -xzf (Join-Path $dl "sw-pr.tar.gz") -C $src
if ($LASTEXITCODE -ne 0) { throw "tar extract failed" }

Set-Location $repo
git fetch origin
git checkout feat/smartwatch-app
git pull origin feat/smartwatch-app

$srcLen = $src.Length
Get-ChildItem -Recurse -Force -File $src | ForEach-Object {
    $rel = $_.FullName.Substring($srcLen).TrimStart([char]92)
    $dest = Join-Path $repo $rel
    $destDir = Split-Path $dest -Parent
    if (-not (Test-Path $destDir)) {
        New-Item -ItemType Directory -Force -Path $destDir | Out-Null
    }
    Copy-Item -Path $_.FullName -Destination $dest -Force
}

Write-Output "=== status ==="
git status -porcelain
git -c core.safecrlf=false add -A
git -c core.safecrlf=false status -sb
$msg = "WhatsApp: long-text truncate to watch budget; VoIP type-0 only (no 0x43 state!=0); include notify_len_probe"
git -c core.safecrlf=false commit -m $msg
if ($LASTEXITCODE -ne 0) { throw "commit failed" }
git push origin feat/smartwatch-app
if ($LASTEXITCODE -ne 0) { throw "push failed" }
Write-Output "=== pushed ==="
git log -1 --oneline
Write-Output "=== merge PR 3 ==="
gh pr merge 3 --merge --approved
if ($LASTEXITCODE -ne 0) { throw "merge failed" }
Write-Output "=== PR 3 merged ==="
gh pr view 3 --json state,mergedAt,mergeCommit -q '.state + " " + (.mergedAt // "") + " " + (.mergeCommit.oid // "")'
