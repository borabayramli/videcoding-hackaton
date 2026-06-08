#Requires -Version 5.1
<#
.SYNOPSIS
    Backend (port 8080) ve/veya frontend (port 3000) süreçlerini sonlandırır.

.PARAMETER Target
    'all' (default) | 'backend' | 'frontend'

.EXAMPLE
    .\scripts\stop-app.ps1
    .\scripts\stop-app.ps1 backend
#>
param(
    [ValidateSet('all','backend','frontend')]
    [string]$Target = 'all'
)

$ErrorActionPreference = 'Continue'
try { chcp 65001 > $null } catch {}
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

function Stop-OnPort {
    param(
        [Parameter(Mandatory)][int]$Port,
        [Parameter(Mandatory)][string]$Name
    )
    $conns = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
    if (-not $conns) {
        Write-Host "[$Name] port $Port boş — bir şey öldürülmedi." -ForegroundColor DarkGray
        return
    }
    $pids = @($conns | Select-Object -ExpandProperty OwningProcess -Unique | Where-Object { $_ -gt 0 })
    if ($pids.Count -eq 0) {
        Write-Host "[$Name] port $Port — PID tespit edilemedi." -ForegroundColor Yellow
        return
    }
    foreach ($targetPid in $pids) {
        try {
            $proc = Get-Process -Id $targetPid -ErrorAction Stop
            $pname = $proc.ProcessName

            # Child process'leri de bul (mvn -> java, npm -> node gibi)
            $children = @()
            try {
                $children = Get-CimInstance Win32_Process -Filter "ParentProcessId=$targetPid" -ErrorAction SilentlyContinue |
                            Select-Object -ExpandProperty ProcessId
            } catch {}

            $allPids = @($targetPid) + $children
            $allPids = $allPids | Sort-Object -Unique

            Write-Host "[$Name] port $Port -> PID $targetPid ($pname). Sonlandırılıyor (+$($children.Count) child)..." -ForegroundColor Yellow
            foreach ($p in $allPids) {
                try { Stop-Process -Id $p -Force -ErrorAction Stop } catch {}
            }
            Write-Host "  [OK] sonlandırıldı." -ForegroundColor Green
        } catch {
            Write-Host "[$Name] PID $targetPid bulunamadı veya zaten kapalı." -ForegroundColor DarkGray
        }
    }
}

switch ($Target) {
    'backend'  { Stop-OnPort -Port 8080 -Name 'Backend' }
    'frontend' { Stop-OnPort -Port 3000 -Name 'Frontend' }
    'all'      {
        Stop-OnPort -Port 8080 -Name 'Backend'
        Stop-OnPort -Port 3000 -Name 'Frontend'
    }
}

Write-Host ""
Write-Host "Durum: .\scripts\status.ps1" -ForegroundColor DarkGray
