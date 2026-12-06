param(
    [string]$BaseUrl = 'http://localhost:3001',
    [string]$HealthUrl = 'http://localhost:8084/actuator/health',
    [string]$LogFile = ''
)

$ErrorActionPreference = 'Stop'
$fallos = 0

function Registrar([string]$Mensaje, [string]$Estado) {
    $linea = "[{0}] {1,-8} {2}" -f (Get-Date -Format 'yyyy-MM-dd HH:mm:ss'), $Estado, $Mensaje
    Write-Host $linea
    if ($LogFile) { Add-Content -Path $LogFile -Value $linea -Encoding UTF8 }
}

try {
    $frontend = curl.exe -s -o NUL -w '%{http_code}' -L $BaseUrl
    if ($frontend -eq '200') { Registrar 'Frontend responde 200' 'OK' }
    else { Registrar "Frontend respondió $frontend" 'FALLO'; $fallos++ }

    $health = curl.exe -s $HealthUrl
    if ($LASTEXITCODE -eq 0 -and $health -match '"status"\s*:\s*"UP"') {
        Registrar 'Backend health = UP' 'OK'
    } else {
        Registrar "Backend health inválido: $health" 'FALLO'; $fallos++
    }

    $csrf = curl.exe -s -o NUL -w '%{http_code}' "$BaseUrl/api/autenticacion/csrf"
    if ($csrf -eq '204') { Registrar 'Endpoint CSRF responde 204' 'OK' }
    else { Registrar "CSRF respondió $csrf" 'FALLO'; $fallos++ }

    $protegido = curl.exe -s -o NUL -w '%{http_code}' "$BaseUrl/api/clientes/paginado"
    if ($protegido -eq '401') { Registrar 'Endpoint protegido sin sesión = 401' 'OK' }
    else { Registrar "Endpoint protegido respondió $protegido (se esperaba 401)" 'FALLO'; $fallos++ }
} catch {
    Registrar "Excepción: $($_.Exception.Message)" 'FALLO'
    $fallos++
}

if ($fallos -gt 0) {
    Registrar "$fallos verificación(es) fallaron" 'FALLO'
    exit 1
}

Registrar 'Smoke test completado sin fallos' 'OK'
exit 0
