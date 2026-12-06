param(
    [string]$Hora = '02:00',
    [string]$Nombre = 'SIGTM Mantenimiento'
)

$ErrorActionPreference = 'Stop'
$script = Join-Path $PSScriptRoot 'mantenimiento.ps1'
if (-not (Test-Path $script)) { throw "No existe $script" }

$comando = "powershell.exe -ExecutionPolicy Bypass -File `"$script`" -IncluirUploads"
Write-Host "Registrando tarea '$Nombre' todos los días a las $Hora..."
schtasks /Create /SC DAILY /TN $Nombre /TR $comando /ST $Hora /RU SYSTEM /F

if ($LASTEXITCODE -ne 0) {
    throw 'No se pudo registrar la tarea. Ejecuta PowerShell como administrador.'
}

Write-Host 'Tarea registrada. Verifica con:' -ForegroundColor Green
Write-Host "schtasks /Query /TN `"$Nombre`" /V /FO LIST"
