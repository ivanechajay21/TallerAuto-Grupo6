import { execFileSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const compose = ['-f', 'docker-compose.postgres.yml', '--env-file', '.env.postgres'];
const db = 'sigtm_db';
const user = 'sigtm_user';

function docker(args, options = {}) {
  return execFileSync('docker', args, { encoding: 'utf8', ...options });
}

function psql(sql) {
  return docker(['compose', ...compose, 'exec', '-T', 'postgres', 'psql', '-U', user, '-d', db, ...sql]);
}

const tables = psql(['-Atc', "select tablename from pg_tables where schemaname='public' order by tablename;"])
  .split(/\r?\n/)
  .map((line) => line.trim())
  .filter(Boolean);

const fks = psql([
  '-A', '-F', '|', '-t', '-c',
  "select tc.table_name, kcu.column_name, ccu.table_name, ccu.column_name " +
  "from information_schema.table_constraints tc " +
  "join information_schema.key_column_usage kcu on tc.constraint_name=kcu.constraint_name and tc.table_schema=kcu.table_schema " +
  "join information_schema.constraint_column_usage ccu on tc.constraint_name=ccu.constraint_name and tc.table_schema=ccu.table_schema " +
  "where tc.constraint_type='FOREIGN KEY' and tc.table_schema='public' order by 1,2;",
])
  .split(/\r?\n/)
  .map((line) => line.trim())
  .filter((line) => line.includes('|'))
  .map((line) => line.split('|'));

docker(['compose', ...compose, 'exec', '-T', 'postgres', 'sh', '-c',
  'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" --schema-only --no-owner --no-privileges -f /tmp/sigtm-schema.sql']);
docker(['cp', 'sigtm_postgres:/tmp/sigtm-schema.sql', path.join(root, 'esquema-postgresql.sql')]);
docker(['compose', ...compose, 'exec', '-T', 'postgres', 'rm', '-f', '/tmp/sigtm-schema.sql']);

let ddl = fs.readFileSync(path.join(root, 'esquema-postgresql.sql'), 'utf8');
ddl = ddl.split(/\r?\n/).filter((line) => !line.startsWith('\\restrict') && !line.startsWith('\\unrestrict')).join('\n');

const grupos = new Map([
  ['Seguridad y usuarios', ['usuarios', 'roles', 'roles_permisos', 'permisos', 'auditoria_logs', 'notificaciones', 'tokens_reseteo_contrasena', 'tokens_verificacion_cuenta', 'solicitudes_demo']],
  ['Operación del taller', ['clientes', 'vehiculos', 'citas', 'recepciones_vehiculo', 'fotos_vehiculo', 'danos_inspeccion', 'ordenes_trabajo', 'items_orden_trabajo']],
  ['Inventario y catálogos', ['productos', 'movimientos_inventario', 'catalog_items', 'catalogo_servicios']],
  ['Facturación', ['facturas', 'notas_credito', 'correlativos_comprobante']],
  ['Compras y abastecimiento', ['proveedores', 'contratos_proveedor', 'evaluaciones_proveedor', 'precios_proveedor', 'incidencias_proveedor', 'ordenes_compra', 'detalles_orden_compra', 'aprobaciones_orden_compra', 'niveles_aprobacion_compra', 'recepciones_compra', 'detalles_recepcion_compra', 'inspecciones_recepcion_compra', 'devoluciones_compra', 'detalles_devolucion_compra', 'historial_orden_compra', 'facturas_proveedor', 'pagos_proveedor', 'seguimientos_compra', 'solicitudes_compra', 'detalles_solicitud_compra', 'historial_solicitud_compra', 'planes_compra', 'detalles_plan_compra', 'presupuestos_compra', 'politicas_reposicion', 'pronosticos_demanda']],
  ['Configuración y sistema', ['configuracion', 'secuencias_codigo']],
]);

const asignadas = new Set([...grupos.values()].flat());
const faltantes = tables.filter((t) => !asignadas.has(t));
if (faltantes.length) grupos.set('Otras tablas', faltantes);

const lineas = [];
const add = (text = '') => lineas.push(text);

add('# Esquema PostgreSQL — SIGTM');
add();
add('> **Proyecto:** SIGTM — Sistema Integral de Gestión de Taller Mecánico  ');
add('> **Motor:** PostgreSQL 16  ');
add('> **Esquema:** `public`  ');
add(`> **Generado:** ${new Date().toISOString().slice(0, 16).replace('T', ' ')}  `);
add(`> **Tablas:** ${tables.length} · **Relaciones FK:** ${fks.length}`);
add();
add('Este documento contiene el esquema real exportado desde la base de datos PostgreSQL del proyecto con `pg_dump --schema-only`. Incluye tablas, columnas, secuencias, claves primarias, claves foráneas, restricciones e índices.');
add();
add('## Contenido');
add();
add('- [Resumen](#resumen)');
add('- [Tablas por módulo](#tablas-por-módulo)');
add('- [Relaciones entre tablas](#relaciones-entre-tablas)');
add('- [Diagrama ER](#diagrama-er)');
add('- [DDL completo](#ddl-completo)');
add('- [Cómo regenerar](#cómo-regenerar)');
add();
add('## Resumen');
add();
add('| Indicador | Valor |');
add('|---|---:|');
add(`| Tablas | ${tables.length} |`);
add(`| Relaciones foráneas | ${fks.length} |`);
add('| Esquema | `public` |');
add('| Codificación | UTF-8 |');
add('| Formato | `pg_dump --schema-only --no-owner --no-privileges` |');
add();
add('## Tablas por módulo');
add();
for (const [grupo, items] of grupos) {
  add(`### ${grupo}`);
  add();
  for (const tabla of items) {
    if (tables.includes(tabla)) add(`- \`${tabla}\``);
  }
  add();
}
add('## Relaciones entre tablas');
add();
add('| Tabla origen | Columna | Tabla destino | Columna destino |');
add('|---|---|---|---|');
for (const [origen, columna, destino, destinoColumna] of fks) {
  add(`| \`${origen}\` | \`${columna}\` | \`${destino}\` | \`${destinoColumna}\` |`);
}
add();
add('## Diagrama ER');
add();
add('```mermaid');
add('erDiagram');
for (const [origen, columna, destino] of fks) {
  add(`    ${destino} ||--o{ ${origen} : "${columna}"`);
}
add('```');
add();
add('## DDL completo');
add();
add('```sql');
add(ddl.trimEnd());
add('```');
add();
add('## Cómo regenerar');
add();
add('```powershell');
add('docker compose -f docker-compose.postgres.yml --env-file .env.postgres exec -T postgres `');
add('  pg_dump -U sigtm_user -d sigtm_db --schema-only --no-owner --no-privileges `');
add('  -f /tmp/sigtm-schema.sql');
add('docker cp sigtm_postgres:/tmp/sigtm-schema.sql .\\esquema-postgresql.sql');
add('```');
add();
add('> **Nota:** este esquema se generó desde la base local. En producción con Supabase se recomienda versionar los cambios con Flyway y no depender de `ddl-auto=update`.');

fs.writeFileSync(path.join(root, 'ESQUEMA-POSTGRESQL.md'), lineas.join('\n') + '\n', 'utf8');

const pgadminHeader = [
  '-- ============================================================',
  '-- Esquema PostgreSQL — SIGTM (compatible con pgAdmin Query Tool)',
  '-- ============================================================',
  '-- IMPORTANTE: ejecutar sobre una base de datos VACÍA.',
  '-- Si la base ya tiene tablas, CREATE TABLE fallará por duplicados.',
  '--',
  '-- Opción para una base de desarrollo (¡destructivo!):',
  '-- DROP SCHEMA public CASCADE;',
  '-- CREATE SCHEMA public;',
  '-- ============================================================',
  '',
].join('\n');

fs.writeFileSync(
  path.join(root, 'esquema-postgresql-pgadmin.sql'),
  pgadminHeader + ddl.trimEnd() + '\n',
  'utf8'
);

console.log(`Generado ESQUEMA-POSTGRESQL.md con ${tables.length} tablas y ${fks.length} relaciones.`);
