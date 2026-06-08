#Requires -Version 5.1
<#
.SYNOPSIS
    Interactive demo client for the Jira REST API (Spring Boot OAuth ROPC bearer).

.DESCRIPTION
    Prompts for credentials + project key once, logs in via POST /oauth/token,
    then offers a numeric menu to exercise every endpoint without copy-pasting curl.

.EXAMPLE
    .\demo.ps1
.EXAMPLE
    $env:JIRA_USER='TCUTOMBUL'; .\demo.ps1
#>

$ErrorActionPreference = 'Stop'
try { chcp 65001 > $null } catch {}
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

# ------------------------- Helpers -------------------------

function Test-ServerUp {
    param([Parameter(Mandatory)][string]$Url)
    # HTTP-based probe: any HTTP response (incl. 4xx/5xx) proves the server is listening.
    # Avoids IPv6/IPv4 mismatch when "localhost" resolves to ::1 but the server binds to 0.0.0.0.
    try {
        $null = Invoke-WebRequest -Uri $Url -Method GET -TimeoutSec 4 `
            -UseBasicParsing -ErrorAction Stop
        return $true
    } catch {
        # Got an HTTP response with an error status? Server is up.
        if ($_.Exception.Response) { return $true }
        # WebException without Response, or socket-level error → server is down.
        return $false
    }
}

function ConvertTo-PlainPassword {
    param([System.Security.SecureString]$Secure)
    if ($null -eq $Secure) { return '' }
    return [System.Net.NetworkCredential]::new('', $Secure).Password
}

function Read-MultilineInput {
    param([string]$Prompt = 'Metni gir (boş satırla bitir):')
    Write-Host $Prompt -ForegroundColor Cyan
    $lines = New-Object System.Collections.Generic.List[string]
    while ($true) {
        $line = Read-Host
        if ([string]::IsNullOrEmpty($line)) { break }
        [void]$lines.Add($line)
    }
    return ($lines -join "`n")
}

function Format-ErrorBody {
    param($ErrorRecord)
    $status = if ($ErrorRecord.Exception.Response) {
        try { [int]$ErrorRecord.Exception.Response.StatusCode } catch { '?' }
    } else { '?' }
    $msg = $ErrorRecord.ErrorDetails.Message
    if ([string]::IsNullOrEmpty($msg)) { $msg = $ErrorRecord.Exception.Message }
    try {
        $obj = $msg | ConvertFrom-Json -ErrorAction Stop
        return [pscustomobject]@{ Status = $status; Body = ($obj | ConvertTo-Json -Depth 10) }
    } catch {
        return [pscustomobject]@{ Status = $status; Body = $msg }
    }
}

# ------------------------- Auth -------------------------

function Get-Token {
    param(
        [Parameter(Mandatory)][string]$Username,
        [Parameter(Mandatory)][string]$Password
    )
    $body = 'grant_type=password' +
            '&username=' + [uri]::EscapeDataString($Username) +
            '&password=' + [uri]::EscapeDataString($Password)
    try {
        $resp = Invoke-RestMethod -Method POST -Uri "$($script:BaseUrl)/oauth/token" `
            -ContentType 'application/x-www-form-urlencoded' -Body $body
        $script:Token = $resp.access_token
        $script:ExpiresAt = (Get-Date).AddSeconds([int]$resp.expires_in)
        $script:Username = $resp.username
        return $true
    } catch {
        $e = Format-ErrorBody $_
        Write-Host "  [LOGIN HATASI] HTTP $($e.Status)" -ForegroundColor Red
        Write-Host "  $($e.Body)" -ForegroundColor DarkRed
        return $false
    }
}

function Revoke-Token {
    if (-not $script:Token) { return }
    try {
        Invoke-RestMethod -Method POST -Uri "$($script:BaseUrl)/oauth/revoke" `
            -ContentType 'application/x-www-form-urlencoded' `
            -Body ('token=' + [uri]::EscapeDataString($script:Token)) -ErrorAction Stop | Out-Null
    } catch {}
}

# ------------------------- API wrapper -------------------------

function Invoke-Jira {
    param(
        [Parameter(Mandatory)][ValidateSet('GET','POST','DELETE','PUT')][string]$Method,
        [Parameter(Mandatory)][string]$Path,
        [object]$JsonBody
    )
    $uri = "$($script:BaseUrl)$Path"
    $headers = @{ 'Authorization' = "Bearer $($script:Token)" }
    $params = @{ Method = $Method; Uri = $uri; Headers = $headers }
    if ($PSBoundParameters.ContainsKey('JsonBody')) {
        $params['ContentType'] = 'application/json'
        $params['Body'] = ($JsonBody | ConvertTo-Json -Depth 10 -Compress)
    }
    try {
        return Invoke-RestMethod @params
    } catch {
        $e = Format-ErrorBody $_
        Write-Host ""
        Write-Host "  [HATA] HTTP $($e.Status) — $Method $Path" -ForegroundColor Red
        Write-Host "  $($e.Body)" -ForegroundColor DarkRed
        return $null
    }
}

# Same as Invoke-Jira but returns @{ Status; Body; Ok } so callers can branch on HTTP code (e.g. 409).
function Invoke-JiraRaw {
    param(
        [Parameter(Mandatory)][ValidateSet('GET','POST','DELETE','PUT')][string]$Method,
        [Parameter(Mandatory)][string]$Path,
        [object]$JsonBody
    )
    $uri = "$($script:BaseUrl)$Path"
    $headers = @{ 'Authorization' = "Bearer $($script:Token)" }
    $params = @{ Method = $Method; Uri = $uri; Headers = $headers;
                 UseBasicParsing = $true; ErrorAction = 'Stop' }
    if ($PSBoundParameters.ContainsKey('JsonBody')) {
        $params['ContentType'] = 'application/json'
        $params['Body'] = ($JsonBody | ConvertTo-Json -Depth 10 -Compress)
    }
    try {
        $resp = Invoke-WebRequest @params
        $body = $null
        if ($resp.Content) {
            try { $body = $resp.Content | ConvertFrom-Json -ErrorAction Stop } catch { $body = $resp.Content }
        }
        return [pscustomobject]@{ Status = [int]$resp.StatusCode; Body = $body; Ok = $true }
    } catch {
        $status = '?'; $body = $null
        $resp = $_.Exception.Response
        if ($resp) {
            try { $status = [int]$resp.StatusCode } catch {}
            # In PS 5.1, $_.ErrorDetails.Message is often empty for Invoke-WebRequest errors;
            # read the response body directly from the stream so we don't lose Jira's JSON body.
            try {
                $stream = $resp.GetResponseStream()
                if ($stream) {
                    $reader = New-Object System.IO.StreamReader($stream)
                    $raw = $reader.ReadToEnd()
                    $reader.Close()
                    if ($raw) {
                        try { $body = $raw | ConvertFrom-Json -ErrorAction Stop } catch { $body = $raw }
                    }
                }
            } catch {}
        }
        if ($null -eq $body) {
            $raw = $_.ErrorDetails.Message
            if (-not $raw) { $raw = $_.Exception.Message }
            try { $body = $raw | ConvertFrom-Json -ErrorAction Stop } catch { $body = $raw }
        }
        return [pscustomobject]@{ Status = $status; Body = $body; Ok = $false }
    }
}

# ------------------------- Display -------------------------

function Show-IssuesTable {
    param($Response)
    if (-not $Response -or -not $Response.issues -or $Response.issues.Count -eq 0) {
        Write-Host "  (sonuç yok)" -ForegroundColor Yellow
        return
    }
    $rows = $Response.issues | ForEach-Object {
        $sum = [string]$_.fields.summary
        if ($sum.Length -gt 70) { $sum = $sum.Substring(0, 67) + '...' }
        [pscustomobject]@{
            Key     = $_.key
            Status  = $_.fields.status.name
            Type    = $_.fields.issuetype.name
            Summary = $sum
        }
    }
    $rows | Format-Table -AutoSize | Out-Host
    Write-Host ("  Toplam: {0}  (gösterilen: {1})" -f $Response.total, $Response.issues.Count) -ForegroundColor DarkGray
}

# ------------------------- Menu actions -------------------------

function MenuAction-List {
    $r = Invoke-Jira -Method GET -Path '/api/issues/me?maxResults=50'
    Show-IssuesTable $r
}

function MenuAction-Detail {
    $key = (Read-Host 'Issue key (örn UF113031-70)').Trim()
    if (-not $key) { return }
    $r = Invoke-Jira -Method GET -Path "/api/issues/$([uri]::EscapeDataString($key))"
    if (-not $r) { return }
    Write-Host ''
    Write-Host ("  {0}  -  {1}" -f $r.key, $r.fields.summary) -ForegroundColor Green
    Write-Host ("  Status   : {0}" -f $r.fields.status.name)
    Write-Host ("  Type     : {0}" -f $r.fields.issuetype.name)
    Write-Host ("  Priority : {0}" -f $r.fields.priority.name)
    Write-Host ("  Assignee : {0}" -f $r.fields.assignee.displayName)
    Write-Host ("  Reporter : {0}" -f $r.fields.reporter.displayName)
    Write-Host ("  Created  : {0}" -f $r.fields.created)
    Write-Host ("  Updated  : {0}" -f $r.fields.updated)
    Write-Host ("  URL      : https://jira.turkcell.com.tr/browse/{0}" -f $r.key)
    if ($r.fields.description) {
        Write-Host "`n  --- Description ---"
        Write-Host ("  " + ($r.fields.description -replace "`n", "`n  ")) -ForegroundColor DarkGray
    }
}

function MenuAction-Comment {
    $key = (Read-Host 'Issue key').Trim()
    if (-not $key) { return }
    $body = Read-MultilineInput 'Yorum metni (boş satırla bitir):'
    if (-not $body) { Write-Host '  (boş yorum, iptal)' -ForegroundColor Yellow; return }
    $confirm = (Read-Host "'$key' üzerine eklensin mi? [y/N]").Trim().ToLower()
    if ($confirm -ne 'y') { Write-Host '  iptal.' -ForegroundColor Yellow; return }
    $r = Invoke-Jira -Method POST -Path "/api/issues/$([uri]::EscapeDataString($key))/comments" -JsonBody @{ body = $body }
    if ($r) { Write-Host ("  [OK] yorum eklendi (id={0})" -f $r.id) -ForegroundColor Green }
}

function MenuAction-Transition {
    $key = (Read-Host 'Issue key').Trim()
    if (-not $key) { return }
    $tr = Invoke-Jira -Method GET -Path "/api/issues/$([uri]::EscapeDataString($key))/transitions"
    if (-not $tr -or -not $tr.transitions -or $tr.transitions.Count -eq 0) {
        Write-Host '  (kullanılabilir transition yok)' -ForegroundColor Yellow
        return
    }
    Write-Host ''
    $tr.transitions | ForEach-Object {
        Write-Host ("  [{0}] {1}  ->  {2}" -f $_.id, $_.name, $_.to.name)
    }
    $tId = (Read-Host "`nTransition ID (boş = iptal)").Trim()
    if (-not $tId) { return }
    $null = Invoke-Jira -Method POST -Path "/api/issues/$([uri]::EscapeDataString($key))/transitions" -JsonBody @{ transitionId = $tId }
    Write-Host '  [OK] transition tetiklendi' -ForegroundColor Green
}

function MenuAction-Jql {
    Write-Host 'Örnek: project = UF113031 AND status != Done' -ForegroundColor DarkGray
    $jql = (Read-Host 'JQL').Trim()
    if (-not $jql) { return }
    $path = '/api/issues/search?jql=' + [uri]::EscapeDataString($jql) + '&maxResults=50'
    $r = Invoke-Jira -Method GET -Path $path
    Show-IssuesTable $r
}

function MenuAction-Create {
    $proj = (Read-Host "Proje key [$($script:ProjectKey)]").Trim()
    if (-not $proj) { $proj = $script:ProjectKey }
    $summary = (Read-Host 'Summary').Trim()
    if (-not $summary) { Write-Host '  summary zorunlu, iptal.' -ForegroundColor Yellow; return }
    $desc = Read-MultilineInput 'Description (boş satırla bitir, atlamak için hemen Enter):'
    $type = (Read-Host 'Issue type [Task]').Trim()
    if (-not $type) { $type = 'Task' }
    $confirm = (Read-Host "'$proj' projesinde '$summary' oluşturulsun mu? [y/N]").Trim().ToLower()
    if ($confirm -ne 'y') { Write-Host '  iptal.' -ForegroundColor Yellow; return }
    $payload = @{ projectKey = $proj; summary = $summary; issueType = $type }
    if ($desc) { $payload['description'] = $desc }
    $r = Invoke-Jira -Method POST -Path '/api/issues' -JsonBody $payload
    if ($r) {
        Write-Host ("  [OK] oluşturuldu: {0}" -f $r.key) -ForegroundColor Green
        Write-Host ("  URL: https://jira.turkcell.com.tr/browse/{0}" -f $r.key)
    }
}

function MenuAction-Delete {
    $key = (Read-Host 'Silinecek issue key').Trim()
    if (-not $key) { return }
    Write-Host '  UYARI: bu işlem geri alınamaz.' -ForegroundColor Yellow
    $confirm = (Read-Host "Onaylamak için key'i tekrar yaz").Trim()
    if ($confirm -ne $key) { Write-Host '  iptal.' -ForegroundColor Yellow; return }
    $null = Invoke-Jira -Method DELETE -Path "/api/issues/$([uri]::EscapeDataString($key))"
    Write-Host '  [OK] silindi' -ForegroundColor Green
}

function MenuAction-Squad {
    $r = Invoke-JiraRaw -Method GET -Path '/api/issues/squad?maxResults=50'

    if ($r.Ok -and $r.Status -eq 200) {
        Show-IssuesTable $r.Body
        return
    }

    if ($r.Status -eq 409) {
        $reason = $null
        if ($r.Body -is [pscustomobject] -or $r.Body -is [hashtable]) { $reason = $r.Body.reason }
        Write-Host ("  Uygun group bulunamadı (reason: {0})." -f $reason) -ForegroundColor Yellow
        Write-Host '  İpucu: application.yml içindeki jira.squad.system-group-patterns regex listesini gözden geçir.' -ForegroundColor DarkGray
        return
    }

    Write-Host ("  [HATA] HTTP {0}" -f $r.Status) -ForegroundColor Red
    if ($r.Body) { Write-Host ("  " + ($r.Body | ConvertTo-Json -Depth 10)) -ForegroundColor DarkRed }
}

function MenuAction-Refresh {
    if (Get-Token -Username $script:Username -Password $script:Password) {
        Write-Host ("  [OK] token yenilendi (expires: {0})" -f $script:ExpiresAt) -ForegroundColor Green
    }
}

# ------------------------- Startup -------------------------

Clear-Host
Write-Host '===========================================' -ForegroundColor Cyan
Write-Host '        JIRA REST API DEMO' -ForegroundColor Cyan
Write-Host '===========================================' -ForegroundColor Cyan
Write-Host ''

$script:BaseUrl    = if ($env:JIRA_API_URL) { $env:JIRA_API_URL } else { 'http://localhost:8080' }
$script:Username   = if ($env:JIRA_USER)    { $env:JIRA_USER }    else { 'TCUTOMBUL' }
$script:ProjectKey = if ($env:JIRA_PROJECT) { $env:JIRA_PROJECT } else { 'UF113031' }
$script:Token      = $null
$script:Password   = $null

$inp = (Read-Host "Base URL [$($script:BaseUrl)]").Trim()
if ($inp) { $script:BaseUrl = $inp }

$inp = (Read-Host "Username [$($script:Username)]").Trim()
if ($inp) { $script:Username = $inp }

$pwSecure = Read-Host 'Password' -AsSecureString
$script:Password = ConvertTo-PlainPassword $pwSecure
if (-not $script:Password) { Write-Host 'Password gerekli.' -ForegroundColor Red; exit 1 }

$inp = (Read-Host "Proje key [$($script:ProjectKey)]").Trim()
if ($inp) { $script:ProjectKey = $inp }

# Server reachability
if (-not (Test-ServerUp $script:BaseUrl)) {
    Write-Host ''
    Write-Host "Sunucu kapalı: $($script:BaseUrl)" -ForegroundColor Red
    Write-Host "Önce 'mvn spring-boot:run' ile başlat." -ForegroundColor Yellow
    exit 1
}

# Login (up to 3 retries on 401)
Write-Host ''
Write-Host 'Login...' -ForegroundColor Cyan
$ok = Get-Token -Username $script:Username -Password $script:Password
$tries = 1
while (-not $ok -and $tries -lt 3) {
    $pwSecure = Read-Host 'Parolayı tekrar gir' -AsSecureString
    $script:Password = ConvertTo-PlainPassword $pwSecure
    if (-not $script:Password) { break }
    $ok = Get-Token -Username $script:Username -Password $script:Password
    $tries++
}
if (-not $ok) {
    Write-Host '3 deneme başarısız, çıkılıyor.' -ForegroundColor Red
    exit 1
}

Write-Host ("Hoş geldin, {0}." -f $script:Username) -ForegroundColor Green
Write-Host ("Token expires: {0}" -f $script:ExpiresAt) -ForegroundColor DarkGray

# ------------------------- Menu loop -------------------------

$running = $true
while ($running) {
    Write-Host ''
    Write-Host '==================== JIRA API DEMO ====================' -ForegroundColor Cyan
    Write-Host '  [1] Tasklarımı listele       (GET /api/issues/me)'
    Write-Host '  [2] Task detayı göster        (GET /api/issues/{key})'
    Write-Host '  [3] Yorum ekle                (POST /api/issues/{key}/comments)'
    Write-Host '  [4] Transition listele+uygula (GET+POST .../transitions)'
    Write-Host '  [5] JQL ile ara               (GET /api/issues/search)'
    Write-Host '  [6] Yeni Task yarat           (POST /api/issues)'
    Write-Host '  [7] Task sil                  (DELETE /api/issues/{key})'
    Write-Host '  [8] Squadımın açık taskları   (GET /api/issues/squad)'
    Write-Host '  [r] Token yenile'
    Write-Host '  [q] Çık'
    Write-Host '=======================================================' -ForegroundColor Cyan
    $c = (Read-Host 'Seçim').Trim().ToLower()
    switch ($c) {
        '1'    { MenuAction-List }
        '2'    { MenuAction-Detail }
        '3'    { MenuAction-Comment }
        '4'    { MenuAction-Transition }
        '5'    { MenuAction-Jql }
        '6'    { MenuAction-Create }
        '7'    { MenuAction-Delete }
        '8'    { MenuAction-Squad }
        'r'    { MenuAction-Refresh }
        'q'    { $running = $false }
        'quit' { $running = $false }
        'exit' { $running = $false }
        default { Write-Host '  bilinmeyen seçim.' -ForegroundColor Yellow }
    }
}

Revoke-Token
Write-Host ''
Write-Host 'Çıkılıyor.' -ForegroundColor Cyan
