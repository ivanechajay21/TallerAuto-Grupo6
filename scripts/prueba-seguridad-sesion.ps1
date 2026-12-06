param(
    [string]$BaseUrl = 'http://localhost:3001/api'
)

$ErrorActionPreference = 'Stop'
$jar = Join-Path $env:TEMP ("sigtm-sec-" + [guid]::NewGuid().ToString('N') + ".txt")
$loginJson = Join-Path $env:TEMP ("sigtm-login-" + [guid]::NewGuid().ToString('N') + ".json")
$badJson = Join-Path $env:TEMP ("sigtm-bad-" + [guid]::NewGuid().ToString('N') + ".json")

function EscribirResultado {
    param([string]$Nombre, [string]$Esperado, [string]$Obtenido)
    $ok = $Esperado -eq $Obtenido
    $estado = if ($ok) { 'PASS' } else { 'FAIL' }
    Write-Output ("{0,-42} esperado={1,-4} obtenido={2,-4} [{3}]" -f $Nombre, $Esperado, $Obtenido, $estado)
}

function ValorCookie {
    param([string]$Nombre)
    if (-not (Test-Path $jar)) { return $null }
    $linea = Get-Content $jar | Where-Object { $_ -match [regex]::Escape($Nombre) } | Select-Object -First 1
    if (-not $linea) { return $null }
    return ($linea -split "`t")[-1]
}

try {
    [IO.File]::WriteAllText($loginJson,
        '{"username":"recepcion","password":"recepcion123","remember":false}',
        [Text.UTF8Encoding]::new($false))
    $usuarioRl = 'usuario-rate-limit-' + (Get-Date -Format 'yyyyMMddHHmmss')
    [IO.File]::WriteAllText($badJson,
        ('{"username":"' + $usuarioRl + '","password":"ClaveIncorrecta123!","remember":false}'),
        [Text.UTF8Encoding]::new($false))

    Write-Output "=== Prueba de seguridad: sesion, CSRF y rate limiting ==="
    Write-Output "URL: $BaseUrl"
    Write-Output "Fecha: $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')"
    Write-Output ""

    $sinSesion = curl.exe -s -o NUL -w '%{http_code}' "$BaseUrl/clientes/paginado"
    EscribirResultado 'Acceso sin sesion a clientes' '401' $sinSesion

    curl.exe -s -o NUL -c $jar "$BaseUrl/autenticacion/csrf" | Out-Null
    $csrf = ValorCookie 'XSRF-TOKEN'
    if (-not $csrf) { throw 'No se obtuvo la cookie XSRF-TOKEN' }

    $login = curl.exe -s -o NUL -w '%{http_code}' -b $jar -c $jar `
        -H 'Content-Type: application/json' -H "X-XSRF-TOKEN: $csrf" `
        --data-binary "@$loginJson" "$BaseUrl/autenticacion/ingresar"
    EscribirResultado 'Login con cuenta de recepcion' '200' $login

    $sesion = ValorCookie 'SIGTM_TOKEN'
    $usuarios = curl.exe -s -o NUL -w '%{http_code}' -b $jar "$BaseUrl/usuarios/paginado"
    EscribirResultado 'Recepcion intenta ver usuarios' '403' $usuarios

    $logoutSin = curl.exe -s -o NUL -w '%{http_code}' -b $jar -c $jar -X POST "$BaseUrl/autenticacion/salir"
    EscribirResultado 'Logout sin cabecera CSRF' '403' $logoutSin

    $logoutCon = curl.exe -s -o NUL -w '%{http_code}' -b $jar -c $jar `
        -H "X-XSRF-TOKEN: $csrf" -X POST "$BaseUrl/autenticacion/salir"
    EscribirResultado 'Logout con cabecera CSRF' '200' $logoutCon

    $tokenViejo = curl.exe -s -o NUL -w '%{http_code}' -H "Cookie: SIGTM_TOKEN=$sesion" "$BaseUrl/autenticacion/perfil"
    EscribirResultado 'Reutilizar token despues del logout' '401' $tokenViejo

    curl.exe -s -o NUL -c $jar "$BaseUrl/autenticacion/csrf" | Out-Null
    $csrf2 = ValorCookie 'XSRF-TOKEN'
    $intentos = @()
    for ($i = 1; $i -le 6; $i++) {
        $intentos += curl.exe -s -o NUL -w '%{http_code}' -b $jar -c $jar `
            -H 'Content-Type: application/json' -H "X-XSRF-TOKEN: $csrf2" `
            --data-binary "@$badJson" "$BaseUrl/autenticacion/ingresar"
    }
    $estadoRl = if ($intentos[5] -eq '429') { 'PASS' } else { 'FAIL' }
    Write-Output ("{0,-42} obtenido={1} [{2}]" -f '5 fallos + 6. intento', ($intentos -join ','), $estadoRl)
    Write-Output ""
    Write-Output "Evidencia generada correctamente."
}
finally {
    Remove-Item $jar, $loginJson, $badJson -ErrorAction SilentlyContinue
}
