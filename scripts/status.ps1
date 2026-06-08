#Requires -Version 5.1
<#
.SYNOPSIS
    Backend (8080) ve frontend (3000) durumunu gösterir.

.EXAMPLE
    .\scripts\status.ps1
#>

$ErrorActionPreference = 'Continue'
try { chcp 65001 > $null } catch {}
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

function Show-PortStatus {
    param(
        [Parameter(Mandatory)][int]$Port,
        [Parameter(Mandatory)][string]$Name,
        [Parameter(Mandatory)][string]$Url
    )
    $conn = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue |
            Select-Object -First 1
    if ($conn) {
        $proc = Get-Process -Id $conn.OwningProcess -ErrorAction SilentlyContinue
        $pname = if ($proc) { $proc.ProcessName } else { '?' }
        $pidStr = $conn.OwningProcess.ToString().PadRight(7)
        Write-Host ("  [UP]   {0,-10} PID {1} ({2,-8})  {3}" -f $Name, $pidStr, $pname, $Url) -ForegroundColor Green
    } else {
        Write-Host ("  [DOWN] {0,-10} {1,-22}  {2}" -f $Name, '', $Url) -ForegroundColor Red
    }
}

Write-Host ""
Write-Host "Servis durumu:" -ForegroundColor Cyan
Show-PortStatus -Port 8080 -Name 'Backend'  -Url 'http://localhost:8080'
Show-PortStatus -Port 3000 -Name 'Frontend' -Url 'http://localhost:3000'
Write-Host ""

# Quick HTTP health probe
Write-Host "Hızlı HTTP probe:" -ForegroundColor Cyan
foreach ($spec in @(
    @{ Name='Backend  '; Url='http://localhost:8080/oauth/token' },
    @{ Name='Frontend '; Url='http://localhost:3000' }
)) {
    $url = $spec.Url
    $name = $spec.Name
    try {
        # /oauth/token POST without body → 400; HTML GET on frontend → 200. Both prove "alive".
        $method = if ($url -like '*oauth/token') { 'POST' } else { 'GET' }
        $resp = Invoke-WebRequest -Uri $url -Method $method -TimeoutSec 3 -UseBasicParsing -ErrorAction Stop
        Write-Host "  $name HTTP $($resp.StatusCode) -> $url" -ForegroundColor Green
    } catch {
        if ($_.Exception.Response) {
            $code = [int]$_.Exception.Response.StatusCode
            Write-Host "  $name HTTP $code -> $url (server responding)" -ForegroundColor Green
        } else {
            Write-Host "  $name no connection -> $url" -ForegroundColor Red
        }
    }
}
Write-Host ""
