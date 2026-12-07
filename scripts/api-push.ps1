param(
    [string]$Message = 'chore: push staged changes via GitHub API',
    [string]$Owner = 'autofee',
    [string]$Repo = 'loom-planner',
    [string]$Branch = 'main',
    [switch]$All
)

# Usage:
#   git add -A
#   powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/api-push.ps1 -Message "feat: xxx"
# Or:
#   powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/api-push.ps1 -All -Message "feat: xxx"
#
# Token is read from .github-token in the repository root and is never written to git config.

$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [Text.Encoding]::UTF8
$OutputEncoding = [Text.Encoding]::UTF8

$repoRoot = (git rev-parse --show-toplevel).Trim()
Set-Location $repoRoot

if ($All) {
    git add -A
}

$tokenFile = Join-Path $repoRoot '.github-token'
if (-not (Test-Path $tokenFile)) {
    throw "Token file not found: $tokenFile"
}
$token = (Get-Content $tokenFile -Raw).Trim()
if ([string]::IsNullOrWhiteSpace($token)) {
    throw "Token file is empty: $tokenFile"
}

$headers = @{
    Authorization = "Bearer $token"
    'User-Agent' = 'loom-api-push'
    Accept = 'application/vnd.github+json'
    'X-GitHub-Api-Version' = '2022-11-28'
}
$base = "https://api.github.com/repos/$Owner/$Repo"

function Invoke-Api([string]$method, [string]$uri, [object]$body = $null) {
    $params = @{
        Uri = $uri
        Method = $method
        Headers = $headers
        TimeoutSec = 120
        ContentType = 'application/json; charset=utf-8'
    }
    if ($null -ne $body) {
        $json = $body | ConvertTo-Json -Depth 100 -Compress
        $params.Body = [Text.Encoding]::UTF8.GetBytes($json)
    }
    try {
        return Invoke-RestMethod @params
    } catch {
        $detail = $_.Exception.Message
        if ($_.ErrorDetails -and $_.ErrorDetails.Message) {
            $detail += "`n" + $_.ErrorDetails.Message
        }
        throw $detail
    }
}

function Invoke-Patch([string]$uri, [object]$body) {
    try {
        return Invoke-Api 'PATCH' $uri $body
    } catch {
        if ($_.Exception.Message -notmatch 'Method') {
            throw
        }
        $json = $body | ConvertTo-Json -Depth 100 -Compress
        $bytes = [Text.Encoding]::UTF8.GetBytes($json)
        $req = [Net.HttpWebRequest]::Create($uri)
        $req.Method = 'PATCH'
        $req.Timeout = 120000
        $req.ContentType = 'application/json; charset=utf-8'
        $req.Accept = 'application/vnd.github+json'
        $req.Headers.Add('Authorization', "Bearer $token")
        $req.Headers.Add('User-Agent', 'loom-api-push')
        $req.Headers.Add('X-GitHub-Api-Version', '2022-11-28')
        $req.ContentLength = $bytes.Length
        $stream = $req.GetRequestStream()
        $stream.Write($bytes, 0, $bytes.Length)
        $stream.Close()
        $resp = $req.GetResponse()
        $reader = New-Object IO.StreamReader($resp.GetResponseStream())
        $text = $reader.ReadToEnd()
        $reader.Close()
        $resp.Close()
        return ($text | ConvertFrom-Json)
    }
}

$localTree = (git write-tree).Trim()

$ref = Invoke-Api 'GET' "$base/git/ref/heads/$Branch"
$headSha = $ref.object.sha
$headCommit = Invoke-Api 'GET' "$base/git/commits/$headSha"
$remoteTree = Invoke-Api 'GET' "$base/git/trees/$($headCommit.tree.sha)?recursive=1"

$remoteMap = @{}
foreach ($item in $remoteTree.tree) {
    if ($item.type -eq 'blob') {
        $remoteMap[$item.path] = @{ sha = $item.sha; mode = $item.mode }
    }
}

$raw = & git -c core.quotepath=false ls-files -s -z
$entries = ($raw -split [char]0) | Where-Object { $_ }
$treeEntries = New-Object System.Collections.Generic.List[object]
$uploaded = 0
$reused = 0

foreach ($entry in $entries) {
    $tab = $entry.IndexOf("`t")
    if ($tab -lt 0) {
        continue
    }

    $meta = $entry.Substring(0, $tab)
    $path = $entry.Substring($tab + 1)
    $parts = $meta -split ' '
    $mode = $parts[0]
    $localSha = $parts[1]

    if ($remoteMap.ContainsKey($path) -and $remoteMap[$path].sha -eq $localSha -and $remoteMap[$path].mode -eq $mode) {
        $sha = $localSha
        $reused++
    } else {
        $tmp = Join-Path $env:TEMP ("gitblob_" + [guid]::NewGuid().ToString('N'))
        $cmd = '/c "git cat-file blob ' + $localSha + ' > "' + $tmp + '""'
        & cmd.exe $cmd | Out-Null
        $actual = (& git hash-object $tmp).Trim()
        if ($actual -ne $localSha) {
            throw "Blob hash mismatch for ${path}: expected $localSha, got $actual"
        }
        $bytes = [IO.File]::ReadAllBytes($tmp)
        Remove-Item $tmp -Force
        $blob = Invoke-Api 'POST' "$base/git/blobs" @{
            content = [Convert]::ToBase64String($bytes)
            encoding = 'base64'
        }
        $sha = $blob.sha
        $uploaded++
    }

    $treeEntries.Add([pscustomobject]@{
        path = $path
        mode = $mode
        type = 'blob'
        sha = $sha
    })
}

$tree = Invoke-Api 'POST' "$base/git/trees" @{ tree = $treeEntries.ToArray() }
if ($tree.sha -ne $localTree) {
    throw "Remote tree mismatch: API=$($tree.sha), local=$localTree"
}

$newCommit = Invoke-Api 'POST' "$base/git/commits" @{
    message = $Message
    tree = $tree.sha
    parents = @($headSha)
}
$null = Invoke-Patch "$base/git/refs/heads/$Branch" @{ sha = $newCommit.sha; force = $false }

$latest = Invoke-Api 'GET' "$base/commits/$Branch"
Write-Output "REMOTE_HEAD=$($latest.sha)"
Write-Output "REMOTE_URL=$($latest.html_url)"
Write-Output "REMOTE_TREE=$($latest.commit.tree.sha)"
Write-Output "LOCAL_INDEX_TREE=$localTree"
Write-Output "TREE_MATCH=$($latest.commit.tree.sha -eq $localTree)"
Write-Output "FILES=$($treeEntries.Count) UPLOADED=$uploaded REUSED=$reused"
