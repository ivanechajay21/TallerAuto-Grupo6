param(
    [switch]$IncluirUploads,
    [switch]$PodarDocker
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$logDir = Join-Path $root 'backups'
New-Item -ItemType Directory -Force $logDir | Out-Null
$log = Join-Path $logDir 'mantenimiento.log'

function Registrar([string]$Mensaje) {
    $linea = "[{0}] {1}" -f (Get-Date -Format 'yyyy-MM-dd HH:mm:ss'), $Mensaje
    Write-Host $linea
    Add-Content -Path $log -Value $linea -Encoding UTF8
}

try {
    Registrar 'Inicio de mantenimiento'

    if ($IncluirUploads) {
        & (Join-Path $PSScriptRoot 'backup-postgres.ps1')
    } else {
        & (Join-Path $PSScriptRoot 'backup-postgres.ps1') -SoloBaseDatos
    }
    if ($LASTEXITCODE -ne 0) { throw "El backup terminó con código $LASTEXITCODE." }

    & (Join-Path $PSScriptRoot 'smoke-test.ps1') -LogFile $log
    if ($LASTEXITCODE -ne 0) { throw 'El smoke test detectó fallos.' }

    if ($PodarDocker) {
        Registrar 'Eliminando imágenes Docker sin uso...'
        docker image prune -f | Out-Host
    }

    Registrar 'Mantenimiento finalizado correctamente'
} catch {
    Registrar "ERROR: $($_.Exception.Message)"
    exit 1
}
