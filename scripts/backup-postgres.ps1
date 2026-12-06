param(
    [string]$EnvFile = (Join-Path (Split-Path -Parent $PSScriptRoot) '.env.postgres'),
    [string]$ComposeFile = (Join-Path (Split-Path -Parent $PSScriptRoot) 'docker-compose.postgres.yml'),
    [string]$BackupDir = (Join-Path (Split-Path -Parent $PSScriptRoot) 'backups'),
    [int]$RetentionDays = 14,
    [switch]$SoloBaseDatos
)

$ErrorActionPreference = 'Stop'
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
New-Item -ItemType Directory -Force $BackupDir | Out-Null
$logFile = Join-Path $BackupDir 'backup.log'

function EscribirLog([string]$Mensaje) {
    $linea = "[{0}] {1}" -f (Get-Date -Format 'yyyy-MM-dd HH:mm:ss'), $Mensaje
    Write-Host $linea
    Add-Content -Path $logFile -Value $linea -Encoding UTF8
}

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

if (-not (Test-Path $EnvFile)) { throw "No existe el archivo de entorno: $EnvFile" }
if (-not (Test-Path $ComposeFile)) { throw "No existe el compose: $ComposeFile" }

$envVars = LeerEnv $EnvFile
$db = $envVars['POSTGRES_DB']
$user = $envVars['POSTGRES_USER']
$password = $envVars['POSTGRES_PASSWORD']
if (-not $db -or -not $user -or -not $password) {
    throw 'Faltan POSTGRES_DB, POSTGRES_USER o POSTGRES_PASSWORD en el archivo de entorno.'
}

$running = docker inspect -f '{{.State.Running}}' sigtm_postgres 2>$null
if ($LASTEXITCODE -ne 0 -or $running.Trim() -ne 'true') {
    throw 'El contenedor sigtm_postgres no está en ejecución. Levanta el stack antes de respaldar.'
}

$dump = Join-Path $BackupDir "sigtm-$stamp.dump"
$tmpContainer = '/tmp/sigtm-backup.dump'

try {
    EscribirLog "Iniciando backup PostgreSQL ($db)"
    docker compose -f $ComposeFile --env-file $EnvFile exec -T `
        -e "PGPASSWORD=$password" postgres pg_dump -U $user -d $db -Fc -f $tmpContainer
    if ($LASTEXITCODE -ne 0) { throw 'pg_dump falló dentro del contenedor.' }

    docker compose -f $ComposeFile --env-file $EnvFile exec -T postgres pg_restore --list $tmpContainer | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'El dump generado no supera la verificación de pg_restore.' }

    docker cp "sigtm_postgres:$tmpContainer" $dump
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo copiar el dump al host.' }
    docker compose -f $ComposeFile --env-file $EnvFile exec -T postgres rm -f $tmpContainer | Out-Null

    $hash = (Get-FileHash -Algorithm SHA256 $dump).Hash
    "$hash  $(Split-Path $dump -Leaf)" | Out-File -Encoding ASCII "$dump.sha256"
    EscribirLog "Backup PostgreSQL OK: $dump"
    EscribirLog "SHA256: $hash"

    if (-not $SoloBaseDatos) {
        $uploadsZip = Join-Path $BackupDir "uploads-$stamp.zip"
        $tmpUploads = Join-Path $env:TEMP ("sigtm-uploads-" + [guid]::NewGuid().ToString('N'))
        try {
            docker cp sigtm_backend_postgres:/app/uploads $tmpUploads
            if ($LASTEXITCODE -ne 0) { throw 'No se pudo copiar /app/uploads desde el backend.' }
            $archivos = @(Get-ChildItem -Path $tmpUploads -Recurse -File)
            if ($archivos.Count -gt 0) {
                Compress-Archive -Path (Join-Path $tmpUploads '*') -DestinationPath $uploadsZip -Force
                EscribirLog "Backup de uploads OK: $uploadsZip ($($archivos.Count) archivos)"
            } else {
                EscribirLog 'Uploads vacío; no se generó archivo comprimido.'
            }
        } finally {
            Remove-Item -Recurse -Force $tmpUploads -ErrorAction SilentlyContinue
        }
    }

    $limite = (Get-Date).AddDays(-$RetentionDays)
    Get-ChildItem -Path $BackupDir -File | Where-Object {
        $_.LastWriteTime -lt $limite -and ($_.Name -like 'sigtm-*.dump' -or $_.Name -like 'uploads-*.zip')
    } | ForEach-Object {
        Remove-Item $_.FullName -Force
        Remove-Item "$($_.FullName).sha256" -Force -ErrorAction SilentlyContinue
        EscribirLog "Retención: eliminado $($_.Name)"
    }

    EscribirLog 'Backup finalizado correctamente.'
} finally {
    docker compose -f $ComposeFile --env-file $EnvFile exec -T postgres rm -f $tmpContainer 2>$null | Out-Null
}
