# Esquema PostgreSQL — SIGTM

> **Proyecto:** SIGTM — Sistema Integral de Gestión de Taller Mecánico  
> **Motor:** PostgreSQL 16  
> **Esquema:** `public`  
> **Generado:** 2026-12-06 17:33  
> **Tablas:** 52 · **Relaciones FK:** 63

Este documento contiene el esquema real exportado desde la base de datos PostgreSQL del proyecto con `pg_dump --schema-only`. Incluye tablas, columnas, secuencias, claves primarias, claves foráneas, restricciones e índices.

## Contenido

- [Resumen](#resumen)
- [Tablas por módulo](#tablas-por-módulo)
- [Relaciones entre tablas](#relaciones-entre-tablas)
- [Diagrama ER](#diagrama-er)
- [DDL completo](#ddl-completo)
- [Cómo regenerar](#cómo-regenerar)

## Resumen

| Indicador | Valor |
|---|---:|
| Tablas | 52 |
| Relaciones foráneas | 63 |
| Esquema | `public` |
| Codificación | UTF-8 |
| Formato | `pg_dump --schema-only --no-owner --no-privileges` |

## Tablas por módulo

### Seguridad y usuarios

- `usuarios`
- `roles`
- `roles_permisos`
- `permisos`
- `auditoria_logs`
- `notificaciones`
- `tokens_reseteo_contrasena`
- `tokens_verificacion_cuenta`
- `solicitudes_demo`

### Operación del taller

- `clientes`
- `vehiculos`
- `citas`
- `recepciones_vehiculo`
- `fotos_vehiculo`
- `danos_inspeccion`
- `ordenes_trabajo`
- `items_orden_trabajo`

### Inventario y catálogos

- `productos`
- `movimientos_inventario`
- `catalog_items`
- `catalogo_servicios`

### Facturación

- `facturas`
- `notas_credito`
- `correlativos_comprobante`

### Compras y abastecimiento

- `proveedores`
- `contratos_proveedor`
- `evaluaciones_proveedor`
- `precios_proveedor`
- `incidencias_proveedor`
- `ordenes_compra`
- `detalles_orden_compra`
- `aprobaciones_orden_compra`
- `niveles_aprobacion_compra`
- `recepciones_compra`
- `detalles_recepcion_compra`
- `inspecciones_recepcion_compra`
- `devoluciones_compra`
- `detalles_devolucion_compra`
- `historial_orden_compra`
- `facturas_proveedor`
- `pagos_proveedor`
- `seguimientos_compra`
- `solicitudes_compra`
- `detalles_solicitud_compra`
- `historial_solicitud_compra`
- `planes_compra`
- `detalles_plan_compra`
- `presupuestos_compra`
- `politicas_reposicion`
- `pronosticos_demanda`

### Configuración y sistema

- `configuracion`
- `secuencias_codigo`

## Relaciones entre tablas

| Tabla origen | Columna | Tabla destino | Columna destino |
|---|---|---|---|
| `aprobaciones_orden_compra` | `nivel_id` | `niveles_aprobacion_compra` | `id` |
| `aprobaciones_orden_compra` | `orden_compra_id` | `ordenes_compra` | `id` |
| `citas` | `cliente_id` | `clientes` | `id` |
| `citas` | `mecanico_id` | `usuarios` | `id` |
| `citas` | `vehiculo_id` | `vehiculos` | `id` |
| `contratos_proveedor` | `proveedor_id` | `proveedores` | `id` |
| `danos_inspeccion` | `recepcion_id` | `recepciones_vehiculo` | `id` |
| `detalles_devolucion_compra` | `detalle_orden_compra_id` | `detalles_orden_compra` | `id` |
| `detalles_devolucion_compra` | `devolucion_id` | `devoluciones_compra` | `id` |
| `detalles_devolucion_compra` | `producto_id` | `productos` | `id` |
| `detalles_orden_compra` | `orden_compra_id` | `ordenes_compra` | `id` |
| `detalles_orden_compra` | `producto_id` | `productos` | `id` |
| `detalles_plan_compra` | `plan_id` | `planes_compra` | `id` |
| `detalles_plan_compra` | `producto_id` | `productos` | `id` |
| `detalles_recepcion_compra` | `detalle_orden_compra_id` | `detalles_orden_compra` | `id` |
| `detalles_recepcion_compra` | `producto_id` | `productos` | `id` |
| `detalles_recepcion_compra` | `recepcion_id` | `recepciones_compra` | `id` |
| `detalles_solicitud_compra` | `producto_id` | `productos` | `id` |
| `detalles_solicitud_compra` | `solicitud_id` | `solicitudes_compra` | `id` |
| `devoluciones_compra` | `orden_compra_id` | `ordenes_compra` | `id` |
| `evaluaciones_proveedor` | `proveedor_id` | `proveedores` | `id` |
| `facturas` | `orden_trabajo_id` | `ordenes_trabajo` | `id` |
| `facturas_proveedor` | `orden_compra_id` | `ordenes_compra` | `id` |
| `fotos_vehiculo` | `recepcion_id` | `recepciones_vehiculo` | `id` |
| `historial_orden_compra` | `orden_compra_id` | `ordenes_compra` | `id` |
| `historial_solicitud_compra` | `solicitud_id` | `solicitudes_compra` | `id` |
| `historial_solicitud_compra` | `usuario_id` | `usuarios` | `id` |
| `incidencias_proveedor` | `orden_compra_id` | `ordenes_compra` | `id` |
| `incidencias_proveedor` | `proveedor_id` | `proveedores` | `id` |
| `inspecciones_recepcion_compra` | `producto_id` | `productos` | `id` |
| `inspecciones_recepcion_compra` | `recepcion_id` | `recepciones_compra` | `id` |
| `items_orden_trabajo` | `mecanico_id` | `usuarios` | `id` |
| `items_orden_trabajo` | `orden_trabajo_id` | `ordenes_trabajo` | `id` |
| `items_orden_trabajo` | `product_id` | `productos` | `id` |
| `items_orden_trabajo` | `servicio_id` | `catalogo_servicios` | `id` |
| `movimientos_inventario` | `producto_id` | `productos` | `id` |
| `movimientos_inventario` | `usuario_id` | `usuarios` | `id` |
| `notas_credito` | `factura_id` | `facturas` | `id` |
| `notas_credito` | `usuario_id` | `usuarios` | `id` |
| `notificaciones` | `usuario_id` | `usuarios` | `id` |
| `ordenes_compra` | `proveedor_id` | `proveedores` | `id` |
| `ordenes_trabajo` | `cita_id` | `citas` | `id` |
| `ordenes_trabajo` | `cliente_id` | `clientes` | `id` |
| `ordenes_trabajo` | `mecanico_id` | `usuarios` | `id` |
| `ordenes_trabajo` | `vehiculo_id` | `vehiculos` | `id` |
| `pagos_proveedor` | `factura_proveedor_id` | `facturas_proveedor` | `id` |
| `politicas_reposicion` | `producto_id` | `productos` | `id` |
| `politicas_reposicion` | `proveedor_preferido_id` | `proveedores` | `id` |
| `precios_proveedor` | `producto_id` | `productos` | `id` |
| `precios_proveedor` | `proveedor_id` | `proveedores` | `id` |
| `pronosticos_demanda` | `producto_id` | `productos` | `id` |
| `recepciones_compra` | `orden_compra_id` | `ordenes_compra` | `id` |
| `recepciones_compra` | `recibido_por_id` | `usuarios` | `id` |
| `recepciones_vehiculo` | `orden_trabajo_id` | `ordenes_trabajo` | `id` |
| `recepciones_vehiculo` | `recibido_por_id` | `usuarios` | `id` |
| `recepciones_vehiculo` | `vehiculo_id` | `vehiculos` | `id` |
| `roles_permisos` | `permiso_id` | `permisos` | `id` |
| `roles_permisos` | `rol_id` | `roles` | `id` |
| `seguimientos_compra` | `orden_compra_id` | `ordenes_compra` | `id` |
| `tokens_reseteo_contrasena` | `usuario_id` | `usuarios` | `id` |
| `tokens_verificacion_cuenta` | `usuario_id` | `usuarios` | `id` |
| `usuarios` | `rol_id` | `roles` | `id` |
| `vehiculos` | `cliente_id` | `clientes` | `id` |

## Diagrama ER

```mermaid
erDiagram
    niveles_aprobacion_compra ||--o{ aprobaciones_orden_compra : "nivel_id"
    ordenes_compra ||--o{ aprobaciones_orden_compra : "orden_compra_id"
    clientes ||--o{ citas : "cliente_id"
    usuarios ||--o{ citas : "mecanico_id"
    vehiculos ||--o{ citas : "vehiculo_id"
    proveedores ||--o{ contratos_proveedor : "proveedor_id"
    recepciones_vehiculo ||--o{ danos_inspeccion : "recepcion_id"
    detalles_orden_compra ||--o{ detalles_devolucion_compra : "detalle_orden_compra_id"
    devoluciones_compra ||--o{ detalles_devolucion_compra : "devolucion_id"
    productos ||--o{ detalles_devolucion_compra : "producto_id"
    ordenes_compra ||--o{ detalles_orden_compra : "orden_compra_id"
    productos ||--o{ detalles_orden_compra : "producto_id"
    planes_compra ||--o{ detalles_plan_compra : "plan_id"
    productos ||--o{ detalles_plan_compra : "producto_id"
    detalles_orden_compra ||--o{ detalles_recepcion_compra : "detalle_orden_compra_id"
    productos ||--o{ detalles_recepcion_compra : "producto_id"
    recepciones_compra ||--o{ detalles_recepcion_compra : "recepcion_id"
    productos ||--o{ detalles_solicitud_compra : "producto_id"
    solicitudes_compra ||--o{ detalles_solicitud_compra : "solicitud_id"
    ordenes_compra ||--o{ devoluciones_compra : "orden_compra_id"
    proveedores ||--o{ evaluaciones_proveedor : "proveedor_id"
    ordenes_trabajo ||--o{ facturas : "orden_trabajo_id"
    ordenes_compra ||--o{ facturas_proveedor : "orden_compra_id"
    recepciones_vehiculo ||--o{ fotos_vehiculo : "recepcion_id"
    ordenes_compra ||--o{ historial_orden_compra : "orden_compra_id"
    solicitudes_compra ||--o{ historial_solicitud_compra : "solicitud_id"
    usuarios ||--o{ historial_solicitud_compra : "usuario_id"
    ordenes_compra ||--o{ incidencias_proveedor : "orden_compra_id"
    proveedores ||--o{ incidencias_proveedor : "proveedor_id"
    productos ||--o{ inspecciones_recepcion_compra : "producto_id"
    recepciones_compra ||--o{ inspecciones_recepcion_compra : "recepcion_id"
    usuarios ||--o{ items_orden_trabajo : "mecanico_id"
    ordenes_trabajo ||--o{ items_orden_trabajo : "orden_trabajo_id"
    productos ||--o{ items_orden_trabajo : "product_id"
    catalogo_servicios ||--o{ items_orden_trabajo : "servicio_id"
    productos ||--o{ movimientos_inventario : "producto_id"
    usuarios ||--o{ movimientos_inventario : "usuario_id"
    facturas ||--o{ notas_credito : "factura_id"
    usuarios ||--o{ notas_credito : "usuario_id"
    usuarios ||--o{ notificaciones : "usuario_id"
    proveedores ||--o{ ordenes_compra : "proveedor_id"
    citas ||--o{ ordenes_trabajo : "cita_id"
    clientes ||--o{ ordenes_trabajo : "cliente_id"
    usuarios ||--o{ ordenes_trabajo : "mecanico_id"
    vehiculos ||--o{ ordenes_trabajo : "vehiculo_id"
    facturas_proveedor ||--o{ pagos_proveedor : "factura_proveedor_id"
    productos ||--o{ politicas_reposicion : "producto_id"
    proveedores ||--o{ politicas_reposicion : "proveedor_preferido_id"
    productos ||--o{ precios_proveedor : "producto_id"
    proveedores ||--o{ precios_proveedor : "proveedor_id"
    productos ||--o{ pronosticos_demanda : "producto_id"
    ordenes_compra ||--o{ recepciones_compra : "orden_compra_id"
    usuarios ||--o{ recepciones_compra : "recibido_por_id"
    ordenes_trabajo ||--o{ recepciones_vehiculo : "orden_trabajo_id"
    usuarios ||--o{ recepciones_vehiculo : "recibido_por_id"
    vehiculos ||--o{ recepciones_vehiculo : "vehiculo_id"
    permisos ||--o{ roles_permisos : "permiso_id"
    roles ||--o{ roles_permisos : "rol_id"
    ordenes_compra ||--o{ seguimientos_compra : "orden_compra_id"
    usuarios ||--o{ tokens_reseteo_contrasena : "usuario_id"
    usuarios ||--o{ tokens_verificacion_cuenta : "usuario_id"
    roles ||--o{ usuarios : "rol_id"
    clientes ||--o{ vehiculos : "cliente_id"
```

## DDL completo

```sql
--
-- PostgreSQL database dump
--


-- Dumped from database version 16.16
-- Dumped by pg_dump version 16.16

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: aprobaciones_orden_compra; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.aprobaciones_orden_compra (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    comment character varying(500),
    decided_at timestamp(6) without time zone NOT NULL,
    decision character varying(20) NOT NULL,
    nivel_id bigint NOT NULL,
    orden_compra_id bigint NOT NULL
);


--
-- Name: aprobaciones_orden_compra_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.aprobaciones_orden_compra ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.aprobaciones_orden_compra_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: auditoria_logs; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.auditoria_logs (
    id bigint NOT NULL,
    accion character varying(50) NOT NULL,
    detalles text,
    entidad character varying(50) NOT NULL,
    entidad_id bigint,
    fecha_hora timestamp(6) without time zone NOT NULL,
    nombre_usuario character varying(50) NOT NULL
);


--
-- Name: auditoria_logs_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.auditoria_logs ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.auditoria_logs_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: catalog_items; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.catalog_items (
    id bigint NOT NULL,
    activo boolean NOT NULL,
    codigo character varying(30),
    nombre character varying(100) NOT NULL,
    orden integer,
    tipo character varying(20) NOT NULL
);


--
-- Name: catalog_items_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.catalog_items ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.catalog_items_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: catalogo_servicios; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.catalogo_servicios (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    activo boolean NOT NULL,
    categoria character varying(50),
    codigo character varying(50) NOT NULL,
    precio_predeterminado numeric(10,2),
    descripcion character varying(255),
    duracion_estimada_minutos integer,
    nombre character varying(100) NOT NULL
);


--
-- Name: catalogo_servicios_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.catalogo_servicios ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.catalogo_servicios_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: citas; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.citas (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    fecha_cita date NOT NULL,
    hora_cita time(0) without time zone NOT NULL,
    duracion_estimada_minutos integer,
    observaciones text,
    prioridad character varying(20),
    servicio_solicitado character varying(150) NOT NULL,
    estado character varying(20) NOT NULL,
    cliente_id bigint NOT NULL,
    mecanico_id bigint,
    vehiculo_id bigint NOT NULL
);


--
-- Name: citas_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.citas ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.citas_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: clientes; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.clientes (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    activo boolean NOT NULL,
    direccion character varying(255),
    codigo character varying(20),
    numero_documento character varying(20) NOT NULL,
    correo character varying(150),
    nombres character varying(100) NOT NULL,
    apellidos character varying(100) NOT NULL,
    observaciones text,
    telefono character varying(20),
    fecha_registro date NOT NULL,
    whatsapp character varying(20)
);


--
-- Name: clientes_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.clientes ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.clientes_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: configuracion; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.configuracion (
    id bigint NOT NULL,
    correo_remitente character varying(120),
    correo_tipo character varying(10),
    notif_alertas_inventario boolean NOT NULL,
    notif_confirmacion_cita boolean NOT NULL,
    notif_recordatorio boolean NOT NULL,
    notif_vehiculo_listo boolean NOT NULL,
    smtp_host character varying(150),
    smtp_puerto integer,
    smtp_seguridad character varying(10),
    taller_correo character varying(120),
    taller_direccion character varying(255),
    taller_horario character varying(150),
    taller_logo text,
    taller_nombre character varying(150),
    taller_ruc character varying(20),
    taller_telefono character varying(30)
);


--
-- Name: configuracion_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.configuracion ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.configuracion_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: contratos_proveedor; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.contratos_proveedor (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    active boolean NOT NULL,
    code character varying(40) NOT NULL,
    currency character varying(10) NOT NULL,
    descuento_porcentaje numeric(5,2) NOT NULL,
    ends_at date NOT NULL,
    compra_minima numeric(12,2) NOT NULL,
    dias_pago integer NOT NULL,
    starts_at date NOT NULL,
    terms character varying(1000),
    proveedor_id bigint NOT NULL,
    CONSTRAINT contratos_proveedor_dias_pago_check CHECK ((dias_pago >= 0))
);


--
-- Name: contratos_proveedor_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.contratos_proveedor ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.contratos_proveedor_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: correlativos_comprobante; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.correlativos_comprobante (
    id bigint NOT NULL,
    anio integer NOT NULL,
    serie character varying(4) NOT NULL,
    tipo_comprobante character varying(20) NOT NULL,
    ultimo bigint NOT NULL,
    CONSTRAINT correlativos_comprobante_tipo_comprobante_check CHECK (((tipo_comprobante)::text = ANY ((ARRAY['FACTURA'::character varying, 'BOLETA'::character varying])::text[])))
);


--
-- Name: correlativos_comprobante_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.correlativos_comprobante ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.correlativos_comprobante_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: danos_inspeccion; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.danos_inspeccion (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    tipo_dano character varying(50) NOT NULL,
    descripcion text,
    observacion text,
    url_foto character varying(255),
    severidad character varying(20),
    zona character varying(50) NOT NULL,
    etiqueta_zona character varying(100) NOT NULL,
    recepcion_id bigint NOT NULL
);


--
-- Name: danos_inspeccion_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.danos_inspeccion ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.danos_inspeccion_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: detalles_devolucion_compra; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.detalles_devolucion_compra (
    id bigint NOT NULL,
    quantity integer NOT NULL,
    unit_cost numeric(12,2) NOT NULL,
    producto_id bigint NOT NULL,
    detalle_orden_compra_id bigint NOT NULL,
    devolucion_id bigint NOT NULL
);


--
-- Name: detalles_devolucion_compra_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.detalles_devolucion_compra ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.detalles_devolucion_compra_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: detalles_orden_compra; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.detalles_orden_compra (
    id bigint NOT NULL,
    cantidad_recibida integer NOT NULL,
    cantidad_solicitada integer NOT NULL,
    cantidad_devuelta integer NOT NULL,
    costo_unitario numeric(12,2) NOT NULL,
    producto_id bigint NOT NULL,
    orden_compra_id bigint NOT NULL
);


--
-- Name: detalles_orden_compra_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.detalles_orden_compra ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.detalles_orden_compra_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: detalles_plan_compra; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.detalles_plan_compra (
    id bigint NOT NULL,
    forecast_quantity integer NOT NULL,
    stock_at_planning integer NOT NULL,
    suggested_quantity integer NOT NULL,
    plan_id bigint NOT NULL,
    producto_id bigint NOT NULL,
    CONSTRAINT detalles_plan_compra_forecast_quantity_check CHECK ((forecast_quantity >= 0)),
    CONSTRAINT detalles_plan_compra_stock_at_planning_check CHECK ((stock_at_planning >= 0)),
    CONSTRAINT detalles_plan_compra_suggested_quantity_check CHECK ((suggested_quantity >= 1))
);


--
-- Name: detalles_plan_compra_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.detalles_plan_compra ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.detalles_plan_compra_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: detalles_recepcion_compra; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.detalles_recepcion_compra (
    id bigint NOT NULL,
    cantidad integer NOT NULL,
    costo_unitario numeric(12,2) NOT NULL,
    producto_id bigint NOT NULL,
    detalle_orden_compra_id bigint NOT NULL,
    recepcion_id bigint NOT NULL
);


--
-- Name: detalles_recepcion_compra_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.detalles_recepcion_compra ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.detalles_recepcion_compra_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: detalles_solicitud_compra; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.detalles_solicitud_compra (
    id bigint NOT NULL,
    quantity integer NOT NULL,
    producto_id bigint NOT NULL,
    solicitud_id bigint NOT NULL
);


--
-- Name: detalles_solicitud_compra_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.detalles_solicitud_compra ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.detalles_solicitud_compra_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: devoluciones_compra; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.devoluciones_compra (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    number character varying(40) NOT NULL,
    reason character varying(500) NOT NULL,
    returned_at timestamp(6) without time zone NOT NULL,
    orden_compra_id bigint NOT NULL
);


--
-- Name: devoluciones_compra_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.devoluciones_compra ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.devoluciones_compra_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: evaluaciones_proveedor; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.evaluaciones_proveedor (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    delivery_score integer NOT NULL,
    evaluation_date date NOT NULL,
    notes character varying(500),
    quality_score integer NOT NULL,
    service_score integer NOT NULL,
    proveedor_id bigint NOT NULL,
    CONSTRAINT evaluaciones_proveedor_delivery_score_check CHECK (((delivery_score >= 1) AND (delivery_score <= 5))),
    CONSTRAINT evaluaciones_proveedor_quality_score_check CHECK (((quality_score >= 1) AND (quality_score <= 5))),
    CONSTRAINT evaluaciones_proveedor_service_score_check CHECK (((service_score >= 1) AND (service_score <= 5)))
);


--
-- Name: evaluaciones_proveedor_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.evaluaciones_proveedor ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.evaluaciones_proveedor_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: facturas; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.facturas (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    correlativo bigint NOT NULL,
    tipo_documento_cliente character varying(10),
    tipo_comprobante character varying(20) NOT NULL,
    numero_factura character varying(30) NOT NULL,
    fecha_emision timestamp(6) without time zone NOT NULL,
    metodo_pago character varying(30),
    serie character varying(4) NOT NULL,
    estado character varying(20) NOT NULL,
    subtotal numeric(10,2) NOT NULL,
    monto_impuesto numeric(10,2) NOT NULL,
    monto_total numeric(10,2) NOT NULL,
    orden_trabajo_id bigint NOT NULL,
    CONSTRAINT facturas_tipo_comprobante_check CHECK (((tipo_comprobante)::text = ANY ((ARRAY['FACTURA'::character varying, 'BOLETA'::character varying])::text[]))),
    CONSTRAINT facturas_tipo_documento_cliente_check CHECK (((tipo_documento_cliente)::text = ANY ((ARRAY['DNI'::character varying, 'RUC'::character varying, 'OTRO'::character varying])::text[])))
);


--
-- Name: facturas_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.facturas ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.facturas_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: facturas_proveedor; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.facturas_proveedor (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    balance numeric(12,2) NOT NULL,
    due_date date NOT NULL,
    issue_date date NOT NULL,
    number character varying(50) NOT NULL,
    status character varying(20) NOT NULL,
    total numeric(12,2) NOT NULL,
    orden_compra_id bigint NOT NULL
);


--
-- Name: facturas_proveedor_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.facturas_proveedor ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.facturas_proveedor_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: fotos_vehiculo; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fotos_vehiculo (
    id bigint NOT NULL,
    categoria character varying(50) NOT NULL,
    url_foto character varying(255) NOT NULL,
    subido_en timestamp(6) without time zone NOT NULL,
    recepcion_id bigint NOT NULL
);


--
-- Name: fotos_vehiculo_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.fotos_vehiculo ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.fotos_vehiculo_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: historial_orden_compra; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.historial_orden_compra (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    details character varying(500),
    event_type character varying(40) NOT NULL,
    estado_nuevo character varying(20),
    occurred_at timestamp(6) without time zone NOT NULL,
    estado_anterior character varying(20),
    orden_compra_id bigint NOT NULL
);


--
-- Name: historial_orden_compra_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.historial_orden_compra ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.historial_orden_compra_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: historial_solicitud_compra; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.historial_solicitud_compra (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    changed_at timestamp(6) without time zone NOT NULL,
    comment character varying(500),
    estado_nuevo character varying(20) NOT NULL,
    estado_anterior character varying(20),
    usuario_id bigint,
    solicitud_id bigint NOT NULL
);


--
-- Name: historial_solicitud_compra_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.historial_solicitud_compra ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.historial_solicitud_compra_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: incidencias_proveedor; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.incidencias_proveedor (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    category character varying(30) NOT NULL,
    description character varying(500) NOT NULL,
    priority character varying(20) NOT NULL,
    reported_at timestamp(6) without time zone NOT NULL,
    resolution character varying(500),
    resolved_at timestamp(6) without time zone,
    status character varying(20) NOT NULL,
    orden_compra_id bigint,
    proveedor_id bigint NOT NULL
);


--
-- Name: incidencias_proveedor_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.incidencias_proveedor ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.incidencias_proveedor_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: inspecciones_recepcion_compra; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.inspecciones_recepcion_compra (
    id bigint NOT NULL,
    accepted_quantity integer NOT NULL,
    inspected_at timestamp(6) without time zone NOT NULL,
    observations character varying(500),
    rejected_quantity integer NOT NULL,
    result character varying(20) NOT NULL,
    producto_id bigint NOT NULL,
    recepcion_id bigint NOT NULL,
    CONSTRAINT inspecciones_recepcion_compra_accepted_quantity_check CHECK ((accepted_quantity >= 0)),
    CONSTRAINT inspecciones_recepcion_compra_rejected_quantity_check CHECK ((rejected_quantity >= 0))
);


--
-- Name: inspecciones_recepcion_compra_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.inspecciones_recepcion_compra ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.inspecciones_recepcion_compra_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: items_orden_trabajo; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.items_orden_trabajo (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    descripcion character varying(150) NOT NULL,
    fecha_fin timestamp(6) without time zone,
    observaciones text,
    precio numeric(10,2) NOT NULL,
    cantidad integer NOT NULL,
    fecha_inicio timestamp(6) without time zone,
    estado character varying(30) NOT NULL,
    mecanico_id bigint,
    product_id bigint,
    servicio_id bigint,
    orden_trabajo_id bigint NOT NULL
);


--
-- Name: items_orden_trabajo_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.items_orden_trabajo ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.items_orden_trabajo_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: movimientos_inventario; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.movimientos_inventario (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    cantidad integer NOT NULL,
    referencia character varying(100),
    fecha_transaccion timestamp(6) without time zone NOT NULL,
    tipo character varying(10) NOT NULL,
    precio_unitario numeric(10,2) NOT NULL,
    producto_id bigint NOT NULL,
    usuario_id bigint NOT NULL
);


--
-- Name: movimientos_inventario_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.movimientos_inventario ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.movimientos_inventario_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: niveles_aprobacion_compra; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.niveles_aprobacion_compra (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    active boolean NOT NULL,
    monto_desde numeric(12,2) NOT NULL,
    monto_hasta numeric(12,2),
    level integer NOT NULL,
    required_approvals integer NOT NULL,
    required_role character varying(50) NOT NULL,
    CONSTRAINT niveles_aprobacion_compra_required_approvals_check CHECK ((required_approvals >= 1))
);


--
-- Name: niveles_aprobacion_compra_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.niveles_aprobacion_compra ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.niveles_aprobacion_compra_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: notas_credito; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.notas_credito (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    importe numeric(12,2) NOT NULL,
    fecha_emision timestamp(6) without time zone NOT NULL,
    numero character varying(40) NOT NULL,
    motivo character varying(500) NOT NULL,
    estado character varying(20) NOT NULL,
    factura_id bigint NOT NULL,
    usuario_id bigint
);


--
-- Name: notas_credito_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.notas_credito ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.notas_credito_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: notificaciones; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.notificaciones (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    enlace character varying(255),
    mensaje text,
    modulo character varying(50) NOT NULL,
    leido boolean NOT NULL,
    titulo character varying(150) NOT NULL,
    usuario_id bigint NOT NULL
);


--
-- Name: notificaciones_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.notificaciones ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.notificaciones_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: ordenes_compra; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ordenes_compra (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    codigo character varying(40) NOT NULL,
    fecha_esperada date,
    fecha_emision date NOT NULL,
    observaciones character varying(500),
    estado character varying(20) NOT NULL,
    total numeric(12,2) NOT NULL,
    proveedor_id bigint NOT NULL
);


--
-- Name: ordenes_compra_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.ordenes_compra ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.ordenes_compra_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: ordenes_trabajo; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ordenes_trabajo (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    kilometraje_actual integer,
    sintomas_cliente text,
    nivel_combustible character varying(20),
    numero_orden character varying(20) NOT NULL,
    prioridad character varying(20) NOT NULL,
    fecha_recepcion timestamp(6) without time zone NOT NULL,
    estado character varying(30) NOT NULL,
    diagnostico_tecnico text,
    danos_visuales text,
    cita_id bigint,
    cliente_id bigint NOT NULL,
    vehiculo_id bigint NOT NULL,
    mecanico_id bigint
);


--
-- Name: ordenes_trabajo_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.ordenes_trabajo ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.ordenes_trabajo_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: pagos_proveedor; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pagos_proveedor (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    amount numeric(12,2) NOT NULL,
    method character varying(30) NOT NULL,
    paid_at timestamp(6) without time zone NOT NULL,
    reference character varying(100),
    factura_proveedor_id bigint NOT NULL
);


--
-- Name: pagos_proveedor_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.pagos_proveedor ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.pagos_proveedor_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: permisos; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.permisos (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    accion character varying(30) NOT NULL,
    codigo character varying(100) NOT NULL,
    descripcion character varying(255),
    modulo character varying(60) NOT NULL,
    nombre character varying(150) NOT NULL,
    submodulo character varying(60) NOT NULL
);


--
-- Name: permisos_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.permisos ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.permisos_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: planes_compra; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.planes_compra (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    code character varying(30) NOT NULL,
    notes character varying(500),
    period character varying(7) NOT NULL,
    status character varying(25) NOT NULL
);


--
-- Name: planes_compra_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.planes_compra ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.planes_compra_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: politicas_reposicion; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.politicas_reposicion (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    activa boolean NOT NULL,
    plazo_entrega_dias integer NOT NULL,
    lote_minimo integer NOT NULL,
    punto_reorden integer NOT NULL,
    stock_objetivo integer NOT NULL,
    proveedor_preferido_id bigint,
    producto_id bigint NOT NULL,
    CONSTRAINT politicas_reposicion_lote_minimo_check CHECK ((lote_minimo >= 1)),
    CONSTRAINT politicas_reposicion_plazo_entrega_dias_check CHECK ((plazo_entrega_dias >= 0)),
    CONSTRAINT politicas_reposicion_punto_reorden_check CHECK ((punto_reorden >= 0)),
    CONSTRAINT politicas_reposicion_stock_objetivo_check CHECK ((stock_objetivo >= 1))
);


--
-- Name: politicas_reposicion_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.politicas_reposicion ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.politicas_reposicion_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: precios_proveedor; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.precios_proveedor (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    activo boolean NOT NULL,
    plazo_dias integer NOT NULL,
    cantidad_minima integer NOT NULL,
    precio_unitario numeric(12,2) NOT NULL,
    vigente_desde date NOT NULL,
    valid_until date,
    producto_id bigint NOT NULL,
    proveedor_id bigint NOT NULL,
    CONSTRAINT precios_proveedor_cantidad_minima_check CHECK ((cantidad_minima >= 1)),
    CONSTRAINT precios_proveedor_plazo_dias_check CHECK ((plazo_dias >= 0))
);


--
-- Name: precios_proveedor_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.precios_proveedor ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.precios_proveedor_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: presupuestos_compra; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.presupuestos_compra (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    active boolean NOT NULL,
    alerta_porcentaje integer NOT NULL,
    limite numeric(12,2) NOT NULL,
    periodo character varying(7) NOT NULL,
    CONSTRAINT presupuestos_compra_alerta_porcentaje_check CHECK (((alerta_porcentaje >= 0) AND (alerta_porcentaje <= 100)))
);


--
-- Name: presupuestos_compra_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.presupuestos_compra ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.presupuestos_compra_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: productos; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.productos (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    activo boolean NOT NULL,
    marca character varying(50),
    categoria character varying(50),
    codigo character varying(50) NOT NULL,
    stock_actual integer NOT NULL,
    descripcion character varying(255),
    stock_minimo integer NOT NULL,
    nombre character varying(150) NOT NULL,
    precio_compra numeric(10,2) NOT NULL,
    precio_venta numeric(10,2) NOT NULL,
    CONSTRAINT productos_stock_actual_check CHECK ((stock_actual >= 0)),
    CONSTRAINT productos_stock_minimo_check CHECK ((stock_minimo >= 0))
);


--
-- Name: productos_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.productos ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.productos_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: pronosticos_demanda; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pronosticos_demanda (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    forecast_quantity integer NOT NULL,
    notes character varying(500),
    period character varying(7) NOT NULL,
    registered_at timestamp(6) without time zone NOT NULL,
    safety_stock integer NOT NULL,
    producto_id bigint NOT NULL,
    CONSTRAINT pronosticos_demanda_forecast_quantity_check CHECK ((forecast_quantity >= 0)),
    CONSTRAINT pronosticos_demanda_safety_stock_check CHECK ((safety_stock >= 0))
);


--
-- Name: pronosticos_demanda_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.pronosticos_demanda ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.pronosticos_demanda_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: proveedores; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.proveedores (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    activo boolean NOT NULL,
    direccion character varying(255),
    razon_social character varying(150) NOT NULL,
    contacto character varying(100),
    correo character varying(120),
    telefono character varying(30),
    ruc character varying(20) NOT NULL
);


--
-- Name: proveedores_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.proveedores ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.proveedores_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: recepciones_compra; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.recepciones_compra (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    observaciones character varying(500),
    numero character varying(40) NOT NULL,
    fecha_recepcion timestamp(6) without time zone NOT NULL,
    orden_compra_id bigint NOT NULL,
    recibido_por_id bigint NOT NULL
);


--
-- Name: recepciones_compra_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.recepciones_compra ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.recepciones_compra_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: recepciones_vehiculo; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.recepciones_vehiculo (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    accesorios text,
    codigo character varying(20) NOT NULL,
    sintomas_cliente text,
    estado_exterior text,
    nivel_combustible character varying(20),
    estado_general text,
    kilometraje integer,
    observaciones text,
    fecha_recepcion timestamp(6) without time zone NOT NULL,
    estado character varying(20) NOT NULL,
    recibido_por_id bigint,
    vehiculo_id bigint NOT NULL,
    orden_trabajo_id bigint
);


--
-- Name: recepciones_vehiculo_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.recepciones_vehiculo ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.recepciones_vehiculo_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: roles; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.roles (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    descripcion character varying(255),
    nombre character varying(50) NOT NULL
);


--
-- Name: roles_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.roles ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.roles_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: roles_permisos; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.roles_permisos (
    rol_id bigint NOT NULL,
    permiso_id bigint NOT NULL
);


--
-- Name: secuencias_codigo; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.secuencias_codigo (
    id bigint NOT NULL,
    codigo character varying(20) NOT NULL,
    ultimo_valor bigint NOT NULL
);


--
-- Name: secuencias_codigo_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.secuencias_codigo ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.secuencias_codigo_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: seguimientos_compra; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.seguimientos_compra (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    actual_arrival date,
    carrier character varying(100),
    dispatched_at date,
    estimated_arrival date,
    notes character varying(500),
    shipping_guide character varying(80),
    status character varying(20) NOT NULL,
    orden_compra_id bigint NOT NULL
);


--
-- Name: seguimientos_compra_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.seguimientos_compra ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.seguimientos_compra_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: solicitudes_compra; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.solicitudes_compra (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    code character varying(255) NOT NULL,
    notes character varying(500),
    requested_at timestamp(6) without time zone NOT NULL,
    status character varying(20) NOT NULL
);


--
-- Name: solicitudes_compra_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.solicitudes_compra ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.solicitudes_compra_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: solicitudes_demo; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.solicitudes_demo (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    email character varying(150) NOT NULL,
    estado character varying(20) NOT NULL,
    mensaje character varying(500),
    nombre character varying(120) NOT NULL,
    plan character varying(60),
    taller character varying(150) NOT NULL,
    whatsapp character varying(30) NOT NULL
);


--
-- Name: solicitudes_demo_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.solicitudes_demo ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.solicitudes_demo_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: tokens_reseteo_contrasena; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.tokens_reseteo_contrasena (
    id bigint NOT NULL,
    fecha_expiracion timestamp(6) without time zone NOT NULL,
    token character varying(64) NOT NULL,
    usado boolean NOT NULL,
    usuario_id bigint NOT NULL
);


--
-- Name: tokens_reseteo_contrasena_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.tokens_reseteo_contrasena ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.tokens_reseteo_contrasena_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: tokens_verificacion_cuenta; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.tokens_verificacion_cuenta (
    id bigint NOT NULL,
    fecha_expiracion timestamp(6) without time zone NOT NULL,
    token character varying(64) NOT NULL,
    usado boolean NOT NULL,
    usuario_id bigint NOT NULL
);


--
-- Name: tokens_verificacion_cuenta_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.tokens_verificacion_cuenta ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.tokens_verificacion_cuenta_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: usuarios; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.usuarios (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    activo boolean NOT NULL,
    url_avatar character varying(255),
    correo character varying(150) NOT NULL,
    ultimo_acceso timestamp(6) without time zone,
    apellidos character varying(100) NOT NULL,
    mfa_habilitado boolean NOT NULL,
    mfa_codigos_recuperacion text,
    mfa_secreto character varying(64),
    nombres character varying(100) NOT NULL,
    contrasena character varying(255) NOT NULL,
    telefono character varying(20),
    version_token integer NOT NULL,
    nombre_usuario character varying(50) NOT NULL,
    rol_id bigint NOT NULL
);


--
-- Name: usuarios_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.usuarios ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.usuarios_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: vehiculos; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.vehiculos (
    id bigint NOT NULL,
    creado_en timestamp(6) without time zone,
    creado_por character varying(255),
    actualizado_en timestamp(6) without time zone,
    actualizado_por character varying(255),
    activo boolean NOT NULL,
    marca character varying(50) NOT NULL,
    codigo character varying(20),
    color character varying(30),
    kilometraje_actual integer,
    tipo_combustible character varying(30),
    modelo character varying(50) NOT NULL,
    observaciones text,
    placa character varying(15) NOT NULL,
    fecha_registro date NOT NULL,
    transmision character varying(30),
    tipo_vehiculo character varying(30),
    vin character varying(50),
    anio_vehiculo integer,
    cliente_id bigint NOT NULL
);


--
-- Name: vehiculos_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.vehiculos ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.vehiculos_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: aprobaciones_orden_compra aprobaciones_orden_compra_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.aprobaciones_orden_compra
    ADD CONSTRAINT aprobaciones_orden_compra_pkey PRIMARY KEY (id);


--
-- Name: auditoria_logs auditoria_logs_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auditoria_logs
    ADD CONSTRAINT auditoria_logs_pkey PRIMARY KEY (id);


--
-- Name: catalog_items catalog_items_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.catalog_items
    ADD CONSTRAINT catalog_items_pkey PRIMARY KEY (id);


--
-- Name: catalogo_servicios catalogo_servicios_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.catalogo_servicios
    ADD CONSTRAINT catalogo_servicios_pkey PRIMARY KEY (id);


--
-- Name: citas citas_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.citas
    ADD CONSTRAINT citas_pkey PRIMARY KEY (id);


--
-- Name: clientes clientes_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.clientes
    ADD CONSTRAINT clientes_pkey PRIMARY KEY (id);


--
-- Name: configuracion configuracion_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.configuracion
    ADD CONSTRAINT configuracion_pkey PRIMARY KEY (id);


--
-- Name: contratos_proveedor contratos_proveedor_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.contratos_proveedor
    ADD CONSTRAINT contratos_proveedor_pkey PRIMARY KEY (id);


--
-- Name: correlativos_comprobante correlativos_comprobante_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correlativos_comprobante
    ADD CONSTRAINT correlativos_comprobante_pkey PRIMARY KEY (id);


--
-- Name: danos_inspeccion danos_inspeccion_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.danos_inspeccion
    ADD CONSTRAINT danos_inspeccion_pkey PRIMARY KEY (id);


--
-- Name: detalles_devolucion_compra detalles_devolucion_compra_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detalles_devolucion_compra
    ADD CONSTRAINT detalles_devolucion_compra_pkey PRIMARY KEY (id);


--
-- Name: detalles_orden_compra detalles_orden_compra_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detalles_orden_compra
    ADD CONSTRAINT detalles_orden_compra_pkey PRIMARY KEY (id);


--
-- Name: detalles_plan_compra detalles_plan_compra_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detalles_plan_compra
    ADD CONSTRAINT detalles_plan_compra_pkey PRIMARY KEY (id);


--
-- Name: detalles_recepcion_compra detalles_recepcion_compra_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detalles_recepcion_compra
    ADD CONSTRAINT detalles_recepcion_compra_pkey PRIMARY KEY (id);


--
-- Name: detalles_solicitud_compra detalles_solicitud_compra_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detalles_solicitud_compra
    ADD CONSTRAINT detalles_solicitud_compra_pkey PRIMARY KEY (id);


--
-- Name: devoluciones_compra devoluciones_compra_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.devoluciones_compra
    ADD CONSTRAINT devoluciones_compra_pkey PRIMARY KEY (id);


--
-- Name: evaluaciones_proveedor evaluaciones_proveedor_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.evaluaciones_proveedor
    ADD CONSTRAINT evaluaciones_proveedor_pkey PRIMARY KEY (id);


--
-- Name: facturas facturas_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.facturas
    ADD CONSTRAINT facturas_pkey PRIMARY KEY (id);


--
-- Name: facturas_proveedor facturas_proveedor_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.facturas_proveedor
    ADD CONSTRAINT facturas_proveedor_pkey PRIMARY KEY (id);


--
-- Name: fotos_vehiculo fotos_vehiculo_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fotos_vehiculo
    ADD CONSTRAINT fotos_vehiculo_pkey PRIMARY KEY (id);


--
-- Name: historial_orden_compra historial_orden_compra_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.historial_orden_compra
    ADD CONSTRAINT historial_orden_compra_pkey PRIMARY KEY (id);


--
-- Name: historial_solicitud_compra historial_solicitud_compra_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.historial_solicitud_compra
    ADD CONSTRAINT historial_solicitud_compra_pkey PRIMARY KEY (id);


--
-- Name: incidencias_proveedor incidencias_proveedor_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.incidencias_proveedor
    ADD CONSTRAINT incidencias_proveedor_pkey PRIMARY KEY (id);


--
-- Name: inspecciones_recepcion_compra inspecciones_recepcion_compra_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.inspecciones_recepcion_compra
    ADD CONSTRAINT inspecciones_recepcion_compra_pkey PRIMARY KEY (id);


--
-- Name: items_orden_trabajo items_orden_trabajo_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.items_orden_trabajo
    ADD CONSTRAINT items_orden_trabajo_pkey PRIMARY KEY (id);


--
-- Name: movimientos_inventario movimientos_inventario_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.movimientos_inventario
    ADD CONSTRAINT movimientos_inventario_pkey PRIMARY KEY (id);


--
-- Name: niveles_aprobacion_compra niveles_aprobacion_compra_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.niveles_aprobacion_compra
    ADD CONSTRAINT niveles_aprobacion_compra_pkey PRIMARY KEY (id);


--
-- Name: notas_credito notas_credito_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notas_credito
    ADD CONSTRAINT notas_credito_pkey PRIMARY KEY (id);


--
-- Name: notificaciones notificaciones_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notificaciones
    ADD CONSTRAINT notificaciones_pkey PRIMARY KEY (id);


--
-- Name: ordenes_compra ordenes_compra_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ordenes_compra
    ADD CONSTRAINT ordenes_compra_pkey PRIMARY KEY (id);


--
-- Name: ordenes_trabajo ordenes_trabajo_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ordenes_trabajo
    ADD CONSTRAINT ordenes_trabajo_pkey PRIMARY KEY (id);


--
-- Name: pagos_proveedor pagos_proveedor_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pagos_proveedor
    ADD CONSTRAINT pagos_proveedor_pkey PRIMARY KEY (id);


--
-- Name: permisos permisos_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.permisos
    ADD CONSTRAINT permisos_pkey PRIMARY KEY (id);


--
-- Name: planes_compra planes_compra_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.planes_compra
    ADD CONSTRAINT planes_compra_pkey PRIMARY KEY (id);


--
-- Name: politicas_reposicion politicas_reposicion_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.politicas_reposicion
    ADD CONSTRAINT politicas_reposicion_pkey PRIMARY KEY (id);


--
-- Name: precios_proveedor precios_proveedor_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.precios_proveedor
    ADD CONSTRAINT precios_proveedor_pkey PRIMARY KEY (id);


--
-- Name: presupuestos_compra presupuestos_compra_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.presupuestos_compra
    ADD CONSTRAINT presupuestos_compra_pkey PRIMARY KEY (id);


--
-- Name: productos productos_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.productos
    ADD CONSTRAINT productos_pkey PRIMARY KEY (id);


--
-- Name: pronosticos_demanda pronosticos_demanda_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pronosticos_demanda
    ADD CONSTRAINT pronosticos_demanda_pkey PRIMARY KEY (id);


--
-- Name: proveedores proveedores_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.proveedores
    ADD CONSTRAINT proveedores_pkey PRIMARY KEY (id);


--
-- Name: recepciones_compra recepciones_compra_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.recepciones_compra
    ADD CONSTRAINT recepciones_compra_pkey PRIMARY KEY (id);


--
-- Name: recepciones_vehiculo recepciones_vehiculo_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.recepciones_vehiculo
    ADD CONSTRAINT recepciones_vehiculo_pkey PRIMARY KEY (id);


--
-- Name: roles_permisos roles_permisos_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.roles_permisos
    ADD CONSTRAINT roles_permisos_pkey PRIMARY KEY (rol_id, permiso_id);


--
-- Name: roles roles_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.roles
    ADD CONSTRAINT roles_pkey PRIMARY KEY (id);


--
-- Name: secuencias_codigo secuencias_codigo_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.secuencias_codigo
    ADD CONSTRAINT secuencias_codigo_pkey PRIMARY KEY (id);


--
-- Name: seguimientos_compra seguimientos_compra_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.seguimientos_compra
    ADD CONSTRAINT seguimientos_compra_pkey PRIMARY KEY (id);


--
-- Name: solicitudes_compra solicitudes_compra_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitudes_compra
    ADD CONSTRAINT solicitudes_compra_pkey PRIMARY KEY (id);


--
-- Name: solicitudes_demo solicitudes_demo_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitudes_demo
    ADD CONSTRAINT solicitudes_demo_pkey PRIMARY KEY (id);


--
-- Name: tokens_reseteo_contrasena tokens_reseteo_contrasena_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tokens_reseteo_contrasena
    ADD CONSTRAINT tokens_reseteo_contrasena_pkey PRIMARY KEY (id);


--
-- Name: tokens_verificacion_cuenta tokens_verificacion_cuenta_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tokens_verificacion_cuenta
    ADD CONSTRAINT tokens_verificacion_cuenta_pkey PRIMARY KEY (id);


--
-- Name: recepciones_compra uk12929rrch08x6yfaur3uk4a7x; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.recepciones_compra
    ADD CONSTRAINT uk12929rrch08x6yfaur3uk4a7x UNIQUE (numero);


--
-- Name: recepciones_vehiculo uk1l8s4g9uah7ctjfva2u15xeae; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.recepciones_vehiculo
    ADD CONSTRAINT uk1l8s4g9uah7ctjfva2u15xeae UNIQUE (codigo);


--
-- Name: precios_proveedor uk2b4o5g42s0hqw8q2oggdu0j41; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.precios_proveedor
    ADD CONSTRAINT uk2b4o5g42s0hqw8q2oggdu0j41 UNIQUE (proveedor_id, producto_id);


--
-- Name: clientes uk2viccgf178bd74vfbq8ctsv8t; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.clientes
    ADD CONSTRAINT uk2viccgf178bd74vfbq8ctsv8t UNIQUE (numero_documento);


--
-- Name: tokens_reseteo_contrasena uk2vnqkf1k9xq1f0o95uje2j2mk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tokens_reseteo_contrasena
    ADD CONSTRAINT uk2vnqkf1k9xq1f0o95uje2j2mk UNIQUE (token);


--
-- Name: secuencias_codigo uk3oj0qbmn0hvepuskc8tdpeo4j; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.secuencias_codigo
    ADD CONSTRAINT uk3oj0qbmn0hvepuskc8tdpeo4j UNIQUE (codigo);


--
-- Name: presupuestos_compra uk4ct0jk5ojai82q3wlr447lxv5; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.presupuestos_compra
    ADD CONSTRAINT uk4ct0jk5ojai82q3wlr447lxv5 UNIQUE (periodo);


--
-- Name: clientes uk65uj4x6cbjp0dxhjya485usn2; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.clientes
    ADD CONSTRAINT uk65uj4x6cbjp0dxhjya485usn2 UNIQUE (codigo);


--
-- Name: seguimientos_compra uk6b82135jxdxwyjoiqygyg4fq4; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.seguimientos_compra
    ADD CONSTRAINT uk6b82135jxdxwyjoiqygyg4fq4 UNIQUE (orden_compra_id);


--
-- Name: vehiculos uk7u5634hjts1hxvag79rd5qf8o; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.vehiculos
    ADD CONSTRAINT uk7u5634hjts1hxvag79rd5qf8o UNIQUE (codigo);


--
-- Name: catalog_items uk_catalog_tipo_codigo; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.catalog_items
    ADD CONSTRAINT uk_catalog_tipo_codigo UNIQUE (tipo, codigo);


--
-- Name: catalog_items uk_catalog_tipo_nombre; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.catalog_items
    ADD CONSTRAINT uk_catalog_tipo_nombre UNIQUE (tipo, nombre);


--
-- Name: correlativos_comprobante uk_correlativo_tipo_serie_anio; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correlativos_comprobante
    ADD CONSTRAINT uk_correlativo_tipo_serie_anio UNIQUE (tipo_comprobante, serie, anio);


--
-- Name: facturas uk_factura_tipo_serie_correlativo; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.facturas
    ADD CONSTRAINT uk_factura_tipo_serie_correlativo UNIQUE (tipo_comprobante, serie, correlativo);


--
-- Name: notas_credito uk_nota_credito_numero; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notas_credito
    ADD CONSTRAINT uk_nota_credito_numero UNIQUE (numero);


--
-- Name: politicas_reposicion uka2vjcpla1tt89uv6ys6cy49l3; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.politicas_reposicion
    ADD CONSTRAINT uka2vjcpla1tt89uv6ys6cy49l3 UNIQUE (producto_id);


--
-- Name: vehiculos uka8w6omovfa10q8eyjalqas391; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.vehiculos
    ADD CONSTRAINT uka8w6omovfa10q8eyjalqas391 UNIQUE (placa);


--
-- Name: usuarios ukcdmw5hxlfj78uf4997i3qyyw5; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.usuarios
    ADD CONSTRAINT ukcdmw5hxlfj78uf4997i3qyyw5 UNIQUE (correo);


--
-- Name: recepciones_vehiculo ukfpo4uvc2l0rytev3rp76m6e8h; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.recepciones_vehiculo
    ADD CONSTRAINT ukfpo4uvc2l0rytev3rp76m6e8h UNIQUE (orden_trabajo_id);


--
-- Name: productos ukh04wpyqwddobltuqq56cp6s05; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.productos
    ADD CONSTRAINT ukh04wpyqwddobltuqq56cp6s05 UNIQUE (codigo);


--
-- Name: devoluciones_compra ukh3237nta80f56kgv720f72hs6; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.devoluciones_compra
    ADD CONSTRAINT ukh3237nta80f56kgv720f72hs6 UNIQUE (number);


--
-- Name: contratos_proveedor ukk3bujighm11ueoeuff4jxq26r; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.contratos_proveedor
    ADD CONSTRAINT ukk3bujighm11ueoeuff4jxq26r UNIQUE (code);


--
-- Name: proveedores ukl2qkpg6gem3abown28yrhqjph; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.proveedores
    ADD CONSTRAINT ukl2qkpg6gem3abown28yrhqjph UNIQUE (ruc);


--
-- Name: planes_compra ukl8njqorx0355bbrqlbskgsqpm; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.planes_compra
    ADD CONSTRAINT ukl8njqorx0355bbrqlbskgsqpm UNIQUE (code);


--
-- Name: roles ukldv0v52e0udsh2h1rs0r0gw1n; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.roles
    ADD CONSTRAINT ukldv0v52e0udsh2h1rs0r0gw1n UNIQUE (nombre);


--
-- Name: facturas ukm3ybkrgx2m3tj1tk6rp7sqjxt; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.facturas
    ADD CONSTRAINT ukm3ybkrgx2m3tj1tk6rp7sqjxt UNIQUE (numero_factura);


--
-- Name: catalogo_servicios ukm9fq51p7n4b4ss3bmq6b3lib5; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.catalogo_servicios
    ADD CONSTRAINT ukm9fq51p7n4b4ss3bmq6b3lib5 UNIQUE (codigo);


--
-- Name: permisos ukmd9j2tw7h6dxprrypo0itpnyp; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.permisos
    ADD CONSTRAINT ukmd9j2tw7h6dxprrypo0itpnyp UNIQUE (nombre);


--
-- Name: facturas ukmnahpkjmn2pykb7lnx3cb7ldg; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.facturas
    ADD CONSTRAINT ukmnahpkjmn2pykb7lnx3cb7ldg UNIQUE (orden_trabajo_id);


--
-- Name: solicitudes_compra ukn0gvo6y5n0hkb4dyixicgr0vl; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.solicitudes_compra
    ADD CONSTRAINT ukn0gvo6y5n0hkb4dyixicgr0vl UNIQUE (code);


--
-- Name: usuarios ukof5vabgukahdwmgxk4kjrbu98; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.usuarios
    ADD CONSTRAINT ukof5vabgukahdwmgxk4kjrbu98 UNIQUE (nombre_usuario);


--
-- Name: ordenes_trabajo ukojya8yy6boo4fojcfocrhrrbn; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ordenes_trabajo
    ADD CONSTRAINT ukojya8yy6boo4fojcfocrhrrbn UNIQUE (cita_id);


--
-- Name: ordenes_trabajo ukpkcksnnugqu2h2jmj8ma26y8o; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ordenes_trabajo
    ADD CONSTRAINT ukpkcksnnugqu2h2jmj8ma26y8o UNIQUE (numero_orden);


--
-- Name: vehiculos ukpvekb11bxgnqi7twk2sewn48q; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.vehiculos
    ADD CONSTRAINT ukpvekb11bxgnqi7twk2sewn48q UNIQUE (vin);


--
-- Name: permisos ukqd54p03hosdl6igbhtn1o1r3l; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.permisos
    ADD CONSTRAINT ukqd54p03hosdl6igbhtn1o1r3l UNIQUE (codigo);


--
-- Name: ordenes_compra ukqq68gwohg27mgkuejdw9e8p99; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ordenes_compra
    ADD CONSTRAINT ukqq68gwohg27mgkuejdw9e8p99 UNIQUE (codigo);


--
-- Name: pronosticos_demanda ukrdkrsjv2pvo1d6et5gjicee6j; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pronosticos_demanda
    ADD CONSTRAINT ukrdkrsjv2pvo1d6et5gjicee6j UNIQUE (producto_id, period);


--
-- Name: tokens_verificacion_cuenta ukspl74uq7pdu1jvl5y24j3mh26; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tokens_verificacion_cuenta
    ADD CONSTRAINT ukspl74uq7pdu1jvl5y24j3mh26 UNIQUE (token);


--
-- Name: niveles_aprobacion_compra ukspntk3fjk0qwmihnjqul16k98; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.niveles_aprobacion_compra
    ADD CONSTRAINT ukspntk3fjk0qwmihnjqul16k98 UNIQUE (level);


--
-- Name: facturas_proveedor ukyixeocomhkjgs4po1ukvaapr; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.facturas_proveedor
    ADD CONSTRAINT ukyixeocomhkjgs4po1ukvaapr UNIQUE (number);


--
-- Name: usuarios usuarios_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.usuarios
    ADD CONSTRAINT usuarios_pkey PRIMARY KEY (id);


--
-- Name: vehiculos vehiculos_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.vehiculos
    ADD CONSTRAINT vehiculos_pkey PRIMARY KEY (id);


--
-- Name: politicas_reposicion fk10cgow86nv1xl1kpxapowwt5v; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.politicas_reposicion
    ADD CONSTRAINT fk10cgow86nv1xl1kpxapowwt5v FOREIGN KEY (producto_id) REFERENCES public.productos(id);


--
-- Name: incidencias_proveedor fk19po6adccgk93g8wnd5m15obw; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.incidencias_proveedor
    ADD CONSTRAINT fk19po6adccgk93g8wnd5m15obw FOREIGN KEY (proveedor_id) REFERENCES public.proveedores(id);


--
-- Name: notificaciones fk1mxbjb81ft61gwlh0kabubndc; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notificaciones
    ADD CONSTRAINT fk1mxbjb81ft61gwlh0kabubndc FOREIGN KEY (usuario_id) REFERENCES public.usuarios(id);


--
-- Name: facturas fk1np4gssiq2ax888bnw8s5vs1n; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.facturas
    ADD CONSTRAINT fk1np4gssiq2ax888bnw8s5vs1n FOREIGN KEY (orden_trabajo_id) REFERENCES public.ordenes_trabajo(id);


--
-- Name: evaluaciones_proveedor fk2w6r9vw5jb7f5gyjj0ourbl7n; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.evaluaciones_proveedor
    ADD CONSTRAINT fk2w6r9vw5jb7f5gyjj0ourbl7n FOREIGN KEY (proveedor_id) REFERENCES public.proveedores(id);


--
-- Name: movimientos_inventario fk36oqksnam23hjdna6ny4oimsm; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.movimientos_inventario
    ADD CONSTRAINT fk36oqksnam23hjdna6ny4oimsm FOREIGN KEY (producto_id) REFERENCES public.productos(id);


--
-- Name: ordenes_trabajo fk3g8byklk5a49twpe5wei2sne8; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ordenes_trabajo
    ADD CONSTRAINT fk3g8byklk5a49twpe5wei2sne8 FOREIGN KEY (mecanico_id) REFERENCES public.usuarios(id);


--
-- Name: ordenes_trabajo fk40i6saxr3kgd5itgfxf1is9bm; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ordenes_trabajo
    ADD CONSTRAINT fk40i6saxr3kgd5itgfxf1is9bm FOREIGN KEY (cita_id) REFERENCES public.citas(id);


--
-- Name: recepciones_compra fk5cv94vfu025ny7c788x74bsjh; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.recepciones_compra
    ADD CONSTRAINT fk5cv94vfu025ny7c788x74bsjh FOREIGN KEY (orden_compra_id) REFERENCES public.ordenes_compra(id);


--
-- Name: detalles_orden_compra fk5meqh3ntsthdona9ung826afc; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detalles_orden_compra
    ADD CONSTRAINT fk5meqh3ntsthdona9ung826afc FOREIGN KEY (orden_compra_id) REFERENCES public.ordenes_compra(id);


--
-- Name: detalles_devolucion_compra fk5xfbhxphopi2x5i4frxn85x2m; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detalles_devolucion_compra
    ADD CONSTRAINT fk5xfbhxphopi2x5i4frxn85x2m FOREIGN KEY (producto_id) REFERENCES public.productos(id);


--
-- Name: recepciones_vehiculo fk68gueiob6116uspy1jajpauxk; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.recepciones_vehiculo
    ADD CONSTRAINT fk68gueiob6116uspy1jajpauxk FOREIGN KEY (vehiculo_id) REFERENCES public.vehiculos(id);


--
-- Name: roles_permisos fk68uamub496itr2vfhvrjuq6ji; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.roles_permisos
    ADD CONSTRAINT fk68uamub496itr2vfhvrjuq6ji FOREIGN KEY (rol_id) REFERENCES public.roles(id);


--
-- Name: historial_solicitud_compra fk69r4nwk4kweqi34npnypkxfg8; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.historial_solicitud_compra
    ADD CONSTRAINT fk69r4nwk4kweqi34npnypkxfg8 FOREIGN KEY (usuario_id) REFERENCES public.usuarios(id);


--
-- Name: items_orden_trabajo fk7fypuan4ln5gp2m9x0rtj6e5m; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.items_orden_trabajo
    ADD CONSTRAINT fk7fypuan4ln5gp2m9x0rtj6e5m FOREIGN KEY (mecanico_id) REFERENCES public.usuarios(id);


--
-- Name: precios_proveedor fk7glp2x5sts1aq75jo76wn8kff; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.precios_proveedor
    ADD CONSTRAINT fk7glp2x5sts1aq75jo76wn8kff FOREIGN KEY (producto_id) REFERENCES public.productos(id);


--
-- Name: citas fk7i6uskq6llvc6owacmq5lv9lp; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.citas
    ADD CONSTRAINT fk7i6uskq6llvc6owacmq5lv9lp FOREIGN KEY (mecanico_id) REFERENCES public.usuarios(id);


--
-- Name: ordenes_compra fk7ximp03n72hmygxmikaapavac; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ordenes_compra
    ADD CONSTRAINT fk7ximp03n72hmygxmikaapavac FOREIGN KEY (proveedor_id) REFERENCES public.proveedores(id);


--
-- Name: items_orden_trabajo fk8ovuocd6dlb347yww5anfgn1j; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.items_orden_trabajo
    ADD CONSTRAINT fk8ovuocd6dlb347yww5anfgn1j FOREIGN KEY (orden_trabajo_id) REFERENCES public.ordenes_trabajo(id);


--
-- Name: detalles_recepcion_compra fk8pkgnf3v97ouwexmy6wfyyu3p; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detalles_recepcion_compra
    ADD CONSTRAINT fk8pkgnf3v97ouwexmy6wfyyu3p FOREIGN KEY (recepcion_id) REFERENCES public.recepciones_compra(id);


--
-- Name: politicas_reposicion fk8psuvau84sbuonjtmw9annwld; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.politicas_reposicion
    ADD CONSTRAINT fk8psuvau84sbuonjtmw9annwld FOREIGN KEY (proveedor_preferido_id) REFERENCES public.proveedores(id);


--
-- Name: ordenes_trabajo fk8tmipf5cufvljctlbrcqt3ojt; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ordenes_trabajo
    ADD CONSTRAINT fk8tmipf5cufvljctlbrcqt3ojt FOREIGN KEY (vehiculo_id) REFERENCES public.vehiculos(id);


--
-- Name: historial_solicitud_compra fk90u9ir8y4w7kpxf88ler5fbdb; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.historial_solicitud_compra
    ADD CONSTRAINT fk90u9ir8y4w7kpxf88ler5fbdb FOREIGN KEY (solicitud_id) REFERENCES public.solicitudes_compra(id);


--
-- Name: detalles_recepcion_compra fk9xd7e1vcxoxvkavr3voyrkmam; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detalles_recepcion_compra
    ADD CONSTRAINT fk9xd7e1vcxoxvkavr3voyrkmam FOREIGN KEY (producto_id) REFERENCES public.productos(id);


--
-- Name: contratos_proveedor fka8te5tr3hdtmebw4vfy7exd76; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.contratos_proveedor
    ADD CONSTRAINT fka8te5tr3hdtmebw4vfy7exd76 FOREIGN KEY (proveedor_id) REFERENCES public.proveedores(id);


--
-- Name: movimientos_inventario fkakkxu577al9vljuur2ahk0lo; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.movimientos_inventario
    ADD CONSTRAINT fkakkxu577al9vljuur2ahk0lo FOREIGN KEY (usuario_id) REFERENCES public.usuarios(id);


--
-- Name: detalles_devolucion_compra fkamy9361em9504egbchu51yj2c; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detalles_devolucion_compra
    ADD CONSTRAINT fkamy9361em9504egbchu51yj2c FOREIGN KEY (detalle_orden_compra_id) REFERENCES public.detalles_orden_compra(id);


--
-- Name: aprobaciones_orden_compra fkanlgf48vsf6mgow99fhe7ku7f; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.aprobaciones_orden_compra
    ADD CONSTRAINT fkanlgf48vsf6mgow99fhe7ku7f FOREIGN KEY (orden_compra_id) REFERENCES public.ordenes_compra(id);


--
-- Name: roles_permisos fkb0mtvm6ueravs9kg2fkuclmsl; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.roles_permisos
    ADD CONSTRAINT fkb0mtvm6ueravs9kg2fkuclmsl FOREIGN KEY (permiso_id) REFERENCES public.permisos(id);


--
-- Name: items_orden_trabajo fkb34uxnhvjx04k5n65r9mty8x0; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.items_orden_trabajo
    ADD CONSTRAINT fkb34uxnhvjx04k5n65r9mty8x0 FOREIGN KEY (servicio_id) REFERENCES public.catalogo_servicios(id);


--
-- Name: recepciones_vehiculo fkc4vx634fmwf876q1qyah0gwd5; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.recepciones_vehiculo
    ADD CONSTRAINT fkc4vx634fmwf876q1qyah0gwd5 FOREIGN KEY (orden_trabajo_id) REFERENCES public.ordenes_trabajo(id);


--
-- Name: vehiculos fkcahovxfmgsos84rxhjaux4cku; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.vehiculos
    ADD CONSTRAINT fkcahovxfmgsos84rxhjaux4cku FOREIGN KEY (cliente_id) REFERENCES public.clientes(id);


--
-- Name: detalles_recepcion_compra fkcwy1spcriciaycuwcpffxunbq; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detalles_recepcion_compra
    ADD CONSTRAINT fkcwy1spcriciaycuwcpffxunbq FOREIGN KEY (detalle_orden_compra_id) REFERENCES public.detalles_orden_compra(id);


--
-- Name: citas fke3bl1mspam9t5c4rmg7feyn3o; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.citas
    ADD CONSTRAINT fke3bl1mspam9t5c4rmg7feyn3o FOREIGN KEY (cliente_id) REFERENCES public.clientes(id);


--
-- Name: fotos_vehiculo fke44e9nm0ick0fccbogjlnt6po; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fotos_vehiculo
    ADD CONSTRAINT fke44e9nm0ick0fccbogjlnt6po FOREIGN KEY (recepcion_id) REFERENCES public.recepciones_vehiculo(id);


--
-- Name: ordenes_trabajo fke6039x9qxrndnhvu2bqbbjc6r; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ordenes_trabajo
    ADD CONSTRAINT fke6039x9qxrndnhvu2bqbbjc6r FOREIGN KEY (cliente_id) REFERENCES public.clientes(id);


--
-- Name: seguimientos_compra fkekppfoqttcj8ll07e9geuheh3; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.seguimientos_compra
    ADD CONSTRAINT fkekppfoqttcj8ll07e9geuheh3 FOREIGN KEY (orden_compra_id) REFERENCES public.ordenes_compra(id);


--
-- Name: detalles_devolucion_compra fkfo3k8s4kdxf1flcqps76c38ya; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detalles_devolucion_compra
    ADD CONSTRAINT fkfo3k8s4kdxf1flcqps76c38ya FOREIGN KEY (devolucion_id) REFERENCES public.devoluciones_compra(id);


--
-- Name: incidencias_proveedor fkfomdo1vuhy5dafsy2jy4s4g7y; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.incidencias_proveedor
    ADD CONSTRAINT fkfomdo1vuhy5dafsy2jy4s4g7y FOREIGN KEY (orden_compra_id) REFERENCES public.ordenes_compra(id);


--
-- Name: precios_proveedor fkhq395yev6rthwkf6wewg2ff5g; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.precios_proveedor
    ADD CONSTRAINT fkhq395yev6rthwkf6wewg2ff5g FOREIGN KEY (proveedor_id) REFERENCES public.proveedores(id);


--
-- Name: aprobaciones_orden_compra fkht54mpevfwgt73phbg6bisv0g; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.aprobaciones_orden_compra
    ADD CONSTRAINT fkht54mpevfwgt73phbg6bisv0g FOREIGN KEY (nivel_id) REFERENCES public.niveles_aprobacion_compra(id);


--
-- Name: recepciones_compra fki4q4g6ow28ycfmp402ygjajd4; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.recepciones_compra
    ADD CONSTRAINT fki4q4g6ow28ycfmp402ygjajd4 FOREIGN KEY (recibido_por_id) REFERENCES public.usuarios(id);


--
-- Name: notas_credito fki52mrqsci7tp7guoqxi95gte2; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notas_credito
    ADD CONSTRAINT fki52mrqsci7tp7guoqxi95gte2 FOREIGN KEY (factura_id) REFERENCES public.facturas(id);


--
-- Name: devoluciones_compra fkju6v6vykjhuauyl53xmf4x1al; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.devoluciones_compra
    ADD CONSTRAINT fkju6v6vykjhuauyl53xmf4x1al FOREIGN KEY (orden_compra_id) REFERENCES public.ordenes_compra(id);


--
-- Name: detalles_plan_compra fkk10cid765ayi35aifbopivdhj; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detalles_plan_compra
    ADD CONSTRAINT fkk10cid765ayi35aifbopivdhj FOREIGN KEY (plan_id) REFERENCES public.planes_compra(id);


--
-- Name: facturas_proveedor fkkxdgaofao7w2gmb5vefq6fuk5; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.facturas_proveedor
    ADD CONSTRAINT fkkxdgaofao7w2gmb5vefq6fuk5 FOREIGN KEY (orden_compra_id) REFERENCES public.ordenes_compra(id);


--
-- Name: inspecciones_recepcion_compra fklxxgukchw8ib1du7xidjv607d; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.inspecciones_recepcion_compra
    ADD CONSTRAINT fklxxgukchw8ib1du7xidjv607d FOREIGN KEY (recepcion_id) REFERENCES public.recepciones_compra(id);


--
-- Name: detalles_solicitud_compra fkm455jujy7eubt368hqhpqgtk8; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detalles_solicitud_compra
    ADD CONSTRAINT fkm455jujy7eubt368hqhpqgtk8 FOREIGN KEY (solicitud_id) REFERENCES public.solicitudes_compra(id);


--
-- Name: historial_orden_compra fkncsuovp3n0y5n9wifk0pd7150; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.historial_orden_compra
    ADD CONSTRAINT fkncsuovp3n0y5n9wifk0pd7150 FOREIGN KEY (orden_compra_id) REFERENCES public.ordenes_compra(id);


--
-- Name: notas_credito fknsh2ilonvoug4b3paob8lsunw; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notas_credito
    ADD CONSTRAINT fknsh2ilonvoug4b3paob8lsunw FOREIGN KEY (usuario_id) REFERENCES public.usuarios(id);


--
-- Name: tokens_verificacion_cuenta fkp9xeipbkbhn416f7ckix19aaf; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tokens_verificacion_cuenta
    ADD CONSTRAINT fkp9xeipbkbhn416f7ckix19aaf FOREIGN KEY (usuario_id) REFERENCES public.usuarios(id);


--
-- Name: tokens_reseteo_contrasena fkpomc2kl4umt94jtbpewpykw6x; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tokens_reseteo_contrasena
    ADD CONSTRAINT fkpomc2kl4umt94jtbpewpykw6x FOREIGN KEY (usuario_id) REFERENCES public.usuarios(id);


--
-- Name: usuarios fkqf5elo4jcq7qrt83oi0qmenjo; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.usuarios
    ADD CONSTRAINT fkqf5elo4jcq7qrt83oi0qmenjo FOREIGN KEY (rol_id) REFERENCES public.roles(id);


--
-- Name: pagos_proveedor fkqyrkl22730xhtck7tt0wcwntn; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pagos_proveedor
    ADD CONSTRAINT fkqyrkl22730xhtck7tt0wcwntn FOREIGN KEY (factura_proveedor_id) REFERENCES public.facturas_proveedor(id);


--
-- Name: detalles_plan_compra fkrqxikrst66yf9jiacf17u26mb; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detalles_plan_compra
    ADD CONSTRAINT fkrqxikrst66yf9jiacf17u26mb FOREIGN KEY (producto_id) REFERENCES public.productos(id);


--
-- Name: inspecciones_recepcion_compra fkru1bodxhpk8ortnei6ovfci21; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.inspecciones_recepcion_compra
    ADD CONSTRAINT fkru1bodxhpk8ortnei6ovfci21 FOREIGN KEY (producto_id) REFERENCES public.productos(id);


--
-- Name: recepciones_vehiculo fkrxlg9asmo9mo3ypk0qvqworp7; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.recepciones_vehiculo
    ADD CONSTRAINT fkrxlg9asmo9mo3ypk0qvqworp7 FOREIGN KEY (recibido_por_id) REFERENCES public.usuarios(id);


--
-- Name: pronosticos_demanda fks8kirn036luov2lc2x9faj3n5; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pronosticos_demanda
    ADD CONSTRAINT fks8kirn036luov2lc2x9faj3n5 FOREIGN KEY (producto_id) REFERENCES public.productos(id);


--
-- Name: detalles_solicitud_compra fksjjuvyfw6gvu3ih7d0k850aoc; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detalles_solicitud_compra
    ADD CONSTRAINT fksjjuvyfw6gvu3ih7d0k850aoc FOREIGN KEY (producto_id) REFERENCES public.productos(id);


--
-- Name: danos_inspeccion fkslh37o1tfq7ndtr2q7vg6h70o; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.danos_inspeccion
    ADD CONSTRAINT fkslh37o1tfq7ndtr2q7vg6h70o FOREIGN KEY (recepcion_id) REFERENCES public.recepciones_vehiculo(id);


--
-- Name: detalles_orden_compra fksrrojuur7rpgcsyhjd62cs653; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detalles_orden_compra
    ADD CONSTRAINT fksrrojuur7rpgcsyhjd62cs653 FOREIGN KEY (producto_id) REFERENCES public.productos(id);


--
-- Name: citas fkssigkoxy91fustsjnqp60gor8; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.citas
    ADD CONSTRAINT fkssigkoxy91fustsjnqp60gor8 FOREIGN KEY (vehiculo_id) REFERENCES public.vehiculos(id);


--
-- Name: items_orden_trabajo fkt9vh9vn599fmf8waj7hna0wa2; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.items_orden_trabajo
    ADD CONSTRAINT fkt9vh9vn599fmf8waj7hna0wa2 FOREIGN KEY (product_id) REFERENCES public.productos(id);


--
-- PostgreSQL database dump complete
--
```

## Cómo regenerar

```powershell
docker compose -f docker-compose.postgres.yml --env-file .env.postgres exec -T postgres `
  pg_dump -U sigtm_user -d sigtm_db --schema-only --no-owner --no-privileges `
  -f /tmp/sigtm-schema.sql
docker cp sigtm_postgres:/tmp/sigtm-schema.sql .\esquema-postgresql.sql
```

> **Nota:** este esquema se generó desde la base local. En producción con Supabase se recomienda versionar los cambios con Flyway y no depender de `ddl-auto=update`.
