param(
    [Parameter(Mandatory = $true)]
    [string]$BackupFile,
    [string]$EnvFile = (Join-Path (Split-Path -Parent $PSScriptRoot) '.env.postgres'),
    [string]$ComposeFile = (Join-Path (Split-Path -Parent $PSScriptRoot) 'docker-compose.postgres.yml'),
    [switch]$Force
)

$ErrorActionPreference = 'Stop'

function LeerEnv([string]$Ruta) {
    $mapa = @{}
    Get-Content $Ruta | Where-Object {
        $_ -match '^\s*[A-Za-z_][A-Za-z0-9_]*=' -and $_ -notmatch '^\s*#'
    } | ForEach-Object {
        $partes = $_ -split '=', 2
        $mapa[$partes[0].Trim()] = $partes[1].Trim()
    }
    return $mapa
}

if (-not (Test-Path $BackupFile)) { throw "No existe el backup: $BackupFile" }
if (-not (Test-Path $EnvFile)) { throw "No existe el archivo de entorno: $EnvFile" }

$envVars = LeerEnv $EnvFile
$db = $envVars['POSTGRES_DB']
$user = $envVars['POSTGRES_USER']
$password = $envVars['POSTGRES_PASSWORD']
if (-not $db -or -not $user -or -not $password) {
    throw 'Faltan POSTGRES_DB, POSTGRES_USER o POSTGRES_PASSWORD en el archivo de entorno.'
}

if (-not $Force) {
    throw @'
RESTAURACIÓN BLOQUEADA.

Esto reemplaza objetos de la base de datos actual. Hazlo primero en una base temporal.
Si estás seguro, repite el comando con -Force.
'@
}

$tmpContainer = '/tmp/sigtm-restore.dump'
$running = docker inspect -f '{{.State.Running}}' sigtm_postgres 2>$null
if ($LASTEXITCODE -ne 0 -or $running.Trim() -ne 'true') {
    throw 'El contenedor sigtm_postgres no está en ejecución.'
}

try {
    Write-Host "Copiando backup a sigtm_postgres..."
    docker cp $BackupFile "sigtm_postgres:$tmpContainer"
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo copiar el backup al contenedor.' }

    Write-Host "Restaurando $db..."
    docker compose -f $ComposeFile --env-file $EnvFile exec -T `
        -e "PGPASSWORD=$password" postgres pg_restore -U $user -d $db `
        --clean --if-exists --no-owner --no-privileges $tmpContainer
    if ($LASTEXITCODE -ne 0) { throw 'pg_restore terminó con errores.' }

    Write-Host 'Restauración completada. Verifica /actuator/health y el smoke test.' -ForegroundColor Green
} finally {
    docker compose -f $ComposeFile --env-file $EnvFile exec -T postgres rm -f $tmpContainer 2>$null | Out-Null
}
