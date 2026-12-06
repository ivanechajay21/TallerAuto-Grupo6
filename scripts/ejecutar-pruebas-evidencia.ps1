param(
    [switch]$IncluirZap
)

$ErrorActionPreference = 'Continue'
$root = Split-Path -Parent $PSScriptRoot
$evidencias = Join-Path $root 'docs\evidencias_pruebas'
New-Item -ItemType Directory -Force $evidencias | Out-Null

function EscribirPaso([string]$Mensaje) {
    Write-Host ""
    Write-Host "=== $Mensaje ===" -ForegroundColor Cyan
}

function EjecutarConCmd {
    param(
        [string]$Comando,
        [string]$Log,
        [int[]]$CodigosPermitidos = @(0)
    )
    cmd /c "$Comando > `"$Log`" 2>&1"
    if ($CodigosPermitidos -notcontains $LASTEXITCODE) {
        Write-Host "  Aviso: el comando terminó con código $LASTEXITCODE. Revisa el log." -ForegroundColor Yellow
    }
}

EscribirPaso 'Verificando Docker'
docker version --format 'Docker {{.Server.Version}}' 2>&1 | Out-Host
if ($LASTEXITCODE -ne 0) {
    throw 'Docker no está disponible. Inicia Docker Desktop y vuelve a ejecutar.'
}

EscribirPaso 'Prueba 1/6 - Unitaria: CitaServiceTest'
Push-Location (Join-Path $root 'backend')
try {
    EjecutarConCmd '.\mvnw.cmd test -Dtest=CitaServiceTest' (Join-Path $evidencias 'software-1-unitaria.log')
} finally { Pop-Location }

EscribirPaso 'Prueba 2/6 - Integración: FacturaIntegrationTest'
Push-Location (Join-Path $root 'backend')
try {
    EjecutarConCmd '.\mvnw.cmd test -Dtest=FacturaIntegrationTest' (Join-Path $evidencias 'software-2-integracion.log')
} finally { Pop-Location }

EscribirPaso 'Prueba 3/6 - E2E: Playwright'
Push-Location (Join-Path $root 'frontend')
try {
    EjecutarConCmd 'npm run test:e2e' (Join-Path $evidencias 'software-3-e2e.log')
} finally { Pop-Location }

EscribirPaso 'Prueba 4/6 - Seguridad SCA: npm audit'
Push-Location (Join-Path $root 'frontend')
try {
    EjecutarConCmd 'npm audit --omit=dev' (Join-Path $evidencias 'seguridad-1-sca.log') -CodigosPermitidos @(0,1)
    EjecutarConCmd 'npm audit --omit=dev --json' (Join-Path $evidencias 'npm-audit.json') -CodigosPermitidos @(0,1)
} finally { Pop-Location }

EscribirPaso 'Prueba 5/6 - Seguridad: autorización, IDOR, CSRF y JWT'
Push-Location (Join-Path $root 'backend')
try {
    EjecutarConCmd '.\mvnw.cmd test -Dtest=AutorizacionEndpointsTest,IdorSeguridadTest,CsrfCookieFilterTest,JwtSeguridadTest' (Join-Path $evidencias 'seguridad-2-autorizacion.log')
} finally { Pop-Location }

EscribirPaso 'Prueba 6/6 - Seguridad: sesión, CSRF y rate limiting'
& powershell -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot 'prueba-seguridad-sesion.ps1') *> (Join-Path $evidencias 'seguridad-3-sesion.log')

if ($IncluirZap) {
    EscribirPaso 'Complemento DAST: OWASP ZAP'
    $zapDir = Join-Path $evidencias 'zap-report'
    New-Item -ItemType Directory -Force $zapDir | Out-Null
    EjecutarConCmd "docker run --rm -v `"$zapDir`":/zap/wrk:rw ghcr.io/zaproxy/zaproxy:stable zap-baseline.py -t http://host.docker.internal:3001 -r zap-report.html -J zap-report.json -I" (Join-Path $evidencias 'zap-baseline.log')
}

EscribirPaso 'Evidencias generadas'
Get-ChildItem $evidencias -Filter '*.log' | Select-Object Name, Length | Format-Table -AutoSize

Write-Host 'Proceso terminado. Revisa docs\evidencias_pruebas.' -ForegroundColor Green
