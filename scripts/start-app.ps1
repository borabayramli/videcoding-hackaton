#Requires -Version 5.1
<#
.SYNOPSIS
    Backend (Spring Boot) ve/veya frontend (Vite) ayrı PowerShell pencerelerinde başlatır.

.PARAMETER Target
    'all' (default) | 'backend' | 'frontend'

.EXAMPLE
    .\scripts\start-app.ps1
    .\scripts\start-app.ps1 backend
    .\scripts\start-app.ps1 -Target frontend
#>
param(
    [ValidateSet('all','backend','frontend')]
    [string]$Target = 'all'
)

$ErrorActionPreference = 'Stop'
try { chcp 65001 > $null } catch {}
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$ROOT = (Resolve-Path "$PSScriptRoot\..").Path
Write-Host "Project root: $ROOT" -ForegroundColor DarkGray

function Test-PortInUse {
    param([int]$Port)
    try {
        return [bool](Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction Stop)
    } catch {
        return $false
    }
}

function Start-InNewWindow {
    param(
        [string]$Title,
        [string]$WorkingDir,
        [string]$Command
    )
    # -NoExit bırakırsak komut bitse bile pencere açık kalır → log'lar görünür
    $fullCommand = "Set-Location -Path '$WorkingDir'; `$Host.UI.RawUI.WindowTitle = '$Title'; $Command"
    Start-Process -FilePath 'powershell.exe' -ArgumentList @('-NoExit','-NoLogo','-Command',$fullCommand) | Out-Null
}

function Start-Backend {
    if (Test-PortInUse -Port 8080) {
        Write-Host "Backend (port 8080) zaten ayakta. Atlandı." -ForegroundColor Yellow
        return
    }
    if (-not (Test-Path "$ROOT\pom.xml")) {
        Write-Host "HATA: $ROOT\pom.xml bulunamadı." -ForegroundColor Red
        return
    }
    Write-Host "Backend başlatılıyor (Spring Boot — http://localhost:8080)..." -ForegroundColor Cyan
    Start-InNewWindow -Title 'JIRA-API Backend' -WorkingDir $ROOT -Command 'mvn spring-boot:run'
    Write-Host "  -> Yeni terminal açıldı. 'Started JiraApiApplication' satırını bekle." -ForegroundColor Green
}

function Start-Frontend {
    if (Test-PortInUse -Port 3000) {
        Write-Host "Frontend (port 3000) zaten ayakta. Atlandı." -ForegroundColor Yellow
        return
    }
    $frontDir = "$ROOT\frontend"
    if (-not (Test-Path "$frontDir\package.json")) {
        Write-Host "HATA: $frontDir\package.json bulunamadı." -ForegroundColor Red
        return
    }
    if (-not (Test-Path "$frontDir\node_modules")) {
        Write-Host "node_modules yok, npm install çalıştırılıyor..." -ForegroundColor Yellow
        Push-Location $frontDir
        try { npm install }
        finally { Pop-Location }
    }
    Write-Host "Frontend başlatılıyor (Vite — http://localhost:3000)..." -ForegroundColor Cyan
    Start-InNewWindow -Title 'JIRA-API Frontend' -WorkingDir $frontDir -Command 'npm run dev'
    Write-Host "  -> Yeni terminal açıldı. 'ready in' satırını bekle." -ForegroundColor Green
}

switch ($Target) {
    'backend'  { Start-Backend }
    'frontend' { Start-Frontend }
    'all'      {
        Start-Backend
        Start-Sleep -Seconds 1
        Start-Frontend
    }
}

Write-Host ""
Write-Host "Durum kontrolü: .\scripts\status.ps1" -ForegroundColor DarkGray
Write-Host "Kapatmak için : .\scripts\stop-app.ps1" -ForegroundColor DarkGray
