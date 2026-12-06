# SIGTM — Sistema Integral de Gestión de Taller Mecánico

![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.1-6DB33F?logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=0B1220)
![TypeScript](https://img.shields.io/badge/TypeScript-5.x-3178C6?logo=typescript&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)

Aplicación web para administrar la operación completa de un taller mecánico: clientes, vehículos, citas, recepción, órdenes de trabajo, inventario, facturación, compras, abastecimiento, usuarios, permisos y auditoría.

![Panel principal](assets/capturas/panel.png)

---

## Contenido

- [Estado del proyecto](#estado-del-proyecto)
- [Funcionalidades](#funcionalidades)
- [Arquitectura](#arquitectura)
- [Tecnologías](#tecnologías)
- [Inicio rápido con Docker](#inicio-rápido-con-docker)
- [Variables de entorno](#variables-de-entorno)
- [Cuentas de demostración](#cuentas-de-demostración)
- [Capturas](#capturas)
- [Pruebas](#pruebas)
- [Estructura del proyecto](#estructura-del-proyecto)
- [Documentación](#documentación)
- [Seguridad y producción](#seguridad-y-producción)

---

## Estado del proyecto

| Indicador | Estado |
|---|---:|
| Backend | **692 pruebas, 0 fallos** |
| Frontend | **108 pruebas, 0 fallos** |
| E2E Playwright | **10/10** (escritorio y móvil) |
| Build frontend | OK |
| Docker | Backend, frontend y PostgreSQL saludables |


El sistema está operativo en un entorno Docker con PostgreSQL y cubre el flujo completo del taller, desde la cita hasta la entrega del vehículo y la facturación.

---

## Funcionalidades

### Operación del taller
- Gestión de clientes, vehículos e historial de servicios.
- Agenda de citas con validación de fechas pasadas y solapamiento de vehículo/mecánico.
- Asignación de mecánico desde la cita y visualización en la orden.
- Recepción digital con inspección visual, daños, accesorios y fotos.
- Órdenes de trabajo con máquina de estados, ítems, repuestos y responsables.
- Entrega sincronizada: recepción ↔ orden ↔ cita.
- Módulo **Mi trabajo** con pestañas Pendientes, En progreso y Completados.

### Inventario y facturación
- Catálogo de productos y servicios.
- Movimientos de entrada, salida, ajustes y devoluciones.
- Alertas de stock bajo.
- Facturación con factura/boleta, series y correlativos.
- Comprobantes PDF, control de pagos y **notas de crédito**.
- Centro de reportes con exportación a PDF y Excel.

### Compras y abastecimiento
- Proveedores, contratos y evaluación de proveedores.
- Órdenes de compra, cotizaciones, aprobaciones multinivel y recepciones.
- Devoluciones, seguimiento logístico y cuentas por pagar.
- Planes de compra, presupuestos, reposición y pronósticos.
- Pestaña **Calidad de proveedores**: incidencias, evaluaciones, precios e inspecciones.

### Administración y seguridad
- Usuarios, roles y matriz de permisos.
- Autenticación JWT en cookie `HttpOnly` + CSRF.
- MFA TOTP para administradores.
- Autoregistro con verificación de correo y recuperación de contraseña por Gmail.
- Auditoría de operaciones y notificaciones internas.
- Configuración de identidad del taller, correo saliente y notificaciones.

### Comercial
- Página de planes en el login: **Taller Pro S/250** y **Taller Empresa S/500**.
- Formulario de **solicitud de demo** separado del registro de usuarios.
- Registro de leads en `solicitudes_demo`.
- Botón **Abrir WhatsApp** con mensaje precargado tras enviar la demo.

---

## Arquitectura

![Arquitectura](assets/arquitectura-sigtm.png)

```text
React 19 + Vite + Tailwind
        │  HTTPS/JSON + cookies HttpOnly + CSRF
        ▼
Spring Boot 4 (API REST, seguridad, reglas de negocio)
        │  JPA / Hibernate
        ▼
PostgreSQL 16
```

- **Frontend:** SPA con rutas protegidas por permisos y carga diferida por módulo.
- **Backend:** API REST con servicios transaccionales, auditoría y DTOs.
- **Base de datos:** PostgreSQL; el perfil `mysql` se conserva para compatibilidad.
- **Correo:** SMTP de Gmail con App Password.
- **Archivos:** carga de imágenes de recepción y logo del taller.

---

## Tecnologías

| Capa | Tecnología |
|---|---|
| Backend | Java 21, Spring Boot 4.1, Spring Security, Spring Data JPA, JWT, Maven |
| Frontend | React 19, TypeScript, Vite 5, Tailwind CSS v4, Axios, Recharts, Lucide |
| Base de datos | PostgreSQL 16 |
| Infraestructura | Docker, Docker Compose, Nginx |
| Pruebas | JUnit 5, Mockito, Vitest, Testing Library, Playwright |
| Correo | Gmail SMTP / App Password |

---

## Inicio rápido con Docker

### Requisitos
- Docker Engine con Docker Compose v2.

### 1. Crear el archivo de entorno

```powershell
Copy-Item .env.postgres.example .env.postgres
```

Edita `.env.postgres` y define como mínimo:

```env
JWT_SECRET=un_secreto_base64_de_al_menos_32_bytes
MAIL_USERNAME=tucuenta@gmail.com
MAIL_PASSWORD=tu_app_password
VITE_WHATSAPP_VENTAS=51947310432
```

> Genera el JWT con `openssl rand -base64 48` o cualquier generador criptográfico.

### 2. Levantar el stack

```powershell
docker compose -f docker-compose.postgres.yml --env-file .env.postgres up -d --build
```

### 3. Abrir los servicios

| Servicio | URL |
|---|---|
| Aplicación web | <http://localhost:3001> |
| API REST | <http://localhost:8084/api> |
| pgAdmin | <http://localhost:8083> |
| PostgreSQL | `localhost:5432` |
| Health check | <http://localhost:8084/actuator/health> |

### 4. Detener el entorno

```powershell
docker compose -f docker-compose.postgres.yml --env-file .env.postgres down
```

Para eliminar también los datos:

```powershell
docker compose -f docker-compose.postgres.yml --env-file .env.postgres down -v
```

---

## Variables de entorno

| Variable | Uso |
|---|---|
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | Base de datos |
| `JWT_SECRET`, `JWT_EXPIRATION_MS` | Firma y vigencia del token |
| `MFA_REQUIRED_FOR_ADMIN` | MFA obligatorio para administradores |
| `COOKIE_SECURE`, `COOKIE_SAME_SITE` | Cookies de sesión |
| `FRONTEND_URL`, `CORS_ALLOWED_ORIGINS` | URL pública y CORS |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` | Gmail SMTP |
| `REGISTRO_LOG_ENLACE` | Enlace de verificación en log (desarrollo) |
| `SEED_DATA` | Datos y cuentas de demostración |
| `VITE_WHATSAPP_VENTAS` | Número comercial del botón de WhatsApp |
| `USE_APACHE_POI` | Exportación Excel en backend |

La guía completa de Gmail se mantiene fuera del repositorio público.

---

## Cuentas de demostración

Con `SEED_DATA=true`:

| Usuario | Contraseña | Rol |
|---|---|---|
| `admin` | `admin123` | Administrador (MFA obligatorio) |
| `gerente` | `gerente123` | Gerente |
| `recepcion` | `recepcion123` | Recepcionista |
| `mecanico` | `mecanico123` | Mecánico |
| `almacen` | `almacen123` | Almacenero |

> **Importante:** cambia todas las contraseñas y desactiva `SEED_DATA` antes de publicar en producción.

---

## Capturas

### Login y planes
| Login | Planes y demo |
|---|---|
| ![Login](assets/capturas/login.png) | ![Planes](assets/capturas/planes.png) |

### Operación
| Panel | Órdenes de trabajo |
|---|---|
| ![Panel](assets/capturas/panel.png) | ![Órdenes](assets/capturas/ordenes.png) |

| Agenda y citas | Compras |
|---|---|
| ![Citas](assets/capturas/citas.png) | ![Compras](assets/capturas/compras.png) |

---

## Pruebas

### Backend

```powershell
cd backend
.\mvnw.cmd test
```

### Frontend

```powershell
cd frontend
npm test
npm run build
```

### E2E Playwright

```powershell
cd frontend
npx playwright install chromium
npm run test:e2e
```

Resultados actuales:

- Backend: **692/692**
- Frontend: **108/108**
- Playwright: **10/10** en escritorio y móvil

---

## Estructura del proyecto

```text
TallerAuto-Grupo6/
├── backend/                  API REST Spring Boot
│   ├── src/main/java/        controladores, servicios, modelos y seguridad
│   ├── src/main/resources/   configuración y perfiles
│   └── src/test/             pruebas JUnit/Mockito
├── frontend/                 SPA React + Vite
│   ├── src/componentes/      componentes compartidos y de interfaz
│   ├── src/paginas/          módulos funcionales
│   ├── src/servicios/        clientes HTTP
│   ├── e2e/                  pruebas Playwright
│   └── nginx.conf            configuración de producción
├── scripts/                  utilidades de métricas
├── docker-compose.postgres.yml
├── .env.postgres.example
├── API.md
└── README.md
```

---

## Documentación

- [API REST](API.md)
- La configuración de Gmail y las guías internas se mantienen fuera del repositorio público.
- Las auditorías y documentación interna se mantienen fuera del repositorio público (`docs/` local).

---

## Seguridad y producción

Antes de desplegar:

1. Cambiar contraseñas de las cuentas de siembra.
2. Establecer `SEED_DATA=false`.
3. Configurar un `JWT_SECRET` único y seguro.
4. Activar HTTPS y `COOKIE_SECURE=true`.
5. Configurar Gmail con App Password y `FRONTEND_URL` real.
6. Restringir CORS al dominio de producción.
7. Programar copias de seguridad de PostgreSQL.
8. Revisar logs, auditoría y rotación de credenciales.
9. Ejecutar `npm audit` y actualizar dependencias.
10. Añadir migraciones Flyway para evolucionar el esquema sin `ddl-auto`.

---

## Composición del repositorio

El proyecto mantiene una proporción equilibrada entre backend y frontend. La configuración `.gitattributes` excluye documentación, evidencias y artefactos generados del conteo de GitHub:

- **Java:** 51,8%
- **TypeScript/TSX:** 47,6%
- **CSS/JS:** 0,6%

---

## Licencia y uso

Proyecto académico/institucional SIGTM. Ajusta la licencia según las condiciones de entrega o publicación del repositorio.
