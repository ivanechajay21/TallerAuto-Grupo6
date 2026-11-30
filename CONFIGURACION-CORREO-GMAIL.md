# Configuración de correo con Gmail — SIGTM

El backend usa Gmail SMTP para la **verificación de cuentas autoregistradas** y la **recuperación de contraseña**.

## 1. Preparar la cuenta Gmail

1. Activa la verificación en dos pasos:
   <https://myaccount.google.com/security>
2. Genera una **Contraseña de aplicaciones** de 16 caracteres:
   <https://myaccount.google.com/apppasswords>
3. Copia la contraseña sin espacios. La contraseña normal de Gmail no funciona por SMTP.

## 2. Configurar `.env.postgres`

```env
MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=tucuenta@gmail.com
MAIL_PASSWORD=abcdefghijklmnop
FRONTEND_URL=http://localhost:3001
REGISTRO_LOG_ENLACE=true
```

- `MAIL_USERNAME`: cuenta Gmail completa.
- `MAIL_PASSWORD`: App Password de 16 caracteres.
- `FRONTEND_URL`: URL pública usada en los enlaces de verificación/recuperación.
- `REGISTRO_LOG_ENLACE=true`: en desarrollo, si falla el SMTP, el enlace queda en el log.

## 3. Aplicar cambios

```powershell
docker compose -f docker-compose.postgres.yml --env-file .env.postgres up -d backend
docker logs sigtm_backend_postgres --tail 50
```

Debe aparecer:

```text
SMTP configurado: host=smtp.gmail.com puerto=587 usuario=tucuenta@gmail.com
```

## 4. Probar el registro

1. Abre <http://localhost:3001>.
2. Crea una cuenta con un correo real.
3. Revisa la bandeja y la carpeta de spam.
4. Si no llega, revisa:

```powershell
docker logs sigtm_backend_postgres --tail 100 | Select-String "verificaci"
```

## Notas

- El remitente visible (`From`) es `MAIL_USERNAME`; Gmail rechaza un `From` distinto de la cuenta autenticada.
- El correo configurado en **Configuración → Correo remitente** se usa como `Reply-To`.
- Si el envío falla, la API responde `correoEnviado=false` y la UI muestra un aviso.
