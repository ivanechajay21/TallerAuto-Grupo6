import { useCallback, useEffect, useMemo, useState } from 'react';
import type { ComponentType, ReactNode } from 'react';
import {
  Activity,
  AlertTriangle,
  CheckCircle2,
  Clock3,
  Cpu,
  Database,
  Gauge,
  HardDrive,
  MemoryStick,
  RefreshCw,
  Server,
  Timer,
  TrendingUp,
  WifiOff,
  XCircle,
} from 'lucide-react';
import {
  Area,
  AreaChart,
  CartesianGrid,
  Legend,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import EncabezadoModulo from '../componentes/interfaz/EncabezadoModulo';
import TarjetaMetrica from '../componentes/interfaz/TarjetaMetrica';
import type { TonoMetrica } from '../componentes/interfaz/TarjetaMetrica';
import { cn } from '../lib/utilidades';
import { useTheme } from '../contexto/ContextoTema';
import { getMonitoreoResumen } from '../servicios/monitoreoServicio';
import type { MonitoreoResumen } from '../servicios/monitoreoServicio';

const INTERVALO_MS = 10_000;
const MAX_PUNTOS = 30;
const panel = 'rounded-2xl border border-slate-200 bg-white p-5 shadow-sm dark:border-slate-800 dark:bg-slate-900';

interface PuntoHistorico {
  hora: string;
  memoria: number;
  cpu: number;
  conexiones: number;
  peticiones: number;
  errores: number;
  latencia: number;
  peticionesAcumuladas: number;
  erroresAcumulados: number;
}

function formatearBytes(bytes: number): string {
  if (!bytes || bytes <= 0) return '—';
  const unidades = ['B', 'KB', 'MB', 'GB'];
  const indice = Math.min(Math.floor(Math.log(bytes) / Math.log(1024)), unidades.length - 1);
  return `${(bytes / 1024 ** indice).toFixed(indice === 0 ? 0 : 1)} ${unidades[indice]}`;
}

function formatearUptime(segundos: number): string {
  if (!segundos || segundos < 0) return '—';
  const total = Math.floor(segundos);
  const dias = Math.floor(total / 86_400);
  const horas = Math.floor((total % 86_400) / 3_600);
  const minutos = Math.floor((total % 3_600) / 60);
  if (dias > 0) return `${dias}d ${horas}h`;
  if (horas > 0) return `${horas}h ${minutos}m`;
  return `${minutos}m ${total % 60}s`;
}

function formatearNumero(valor: number): string {
  return new Intl.NumberFormat('es-PE').format(Math.round(valor || 0));
}

function etiquetaComponente(nombre: string): string {
  const etiquetas: Record<string, string> = {
    db: 'Base de datos',
    diskSpace: 'Espacio en disco',
    uploads: 'Directorio de uploads',
    ping: 'Aplicación',
    livenessState: 'Liveness',
    readinessState: 'Readiness',
  };
  return etiquetas[nombre] || nombre;
}

function tonoEstado(estado: string): TonoMetrica {
  if (estado === 'UP') return 'emerald';
  if (estado === 'DOWN') return 'red';
  return 'amber';
}

function TarjetaGrafico({
  titulo,
  descripcion,
  icon: Icon,
  children,
}: {
  titulo: string;
  descripcion: string;
  icon: ComponentType<{ size?: number; className?: string }>;
  children: ReactNode;
}) {
  return (
    <section className={panel}>
      <div className="mb-4 flex items-start gap-3">
        <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-blue-50 text-blue-600 dark:bg-blue-500/15 dark:text-blue-300">
          <Icon size={17} />
        </div>
        <div>
          <h2 className="text-sm font-semibold text-slate-900 dark:text-white">{titulo}</h2>
          <p className="mt-0.5 text-xs text-slate-500 dark:text-slate-400">{descripcion}</p>
        </div>
      </div>
      {children}
    </section>
  );
}

export default function Monitoreo() {
  const { theme } = useTheme();
  const [resumen, setResumen] = useState<MonitoreoResumen | null>(null);
  const [historico, setHistorico] = useState<PuntoHistorico[]>([]);
  const [loading, setLoading] = useState(true);
  const [actualizando, setActualizando] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [auto, setAuto] = useState(true);
  const [ultimaActualizacion, setUltimaActualizacion] = useState<Date | null>(null);

  const cargar = useCallback(async () => {
    setActualizando(true);
    try {
      const datos = await getMonitoreoResumen();
      setResumen(datos);
      setError(null);
      setUltimaActualizacion(new Date());

      setHistorico((anterior) => {
        const previo = anterior[anterior.length - 1];
        const hora = new Date(datos.timestamp);
        const etiquetaHora = Number.isNaN(hora.getTime())
          ? new Date().toLocaleTimeString('es-PE', { hour12: false })
          : hora.toLocaleTimeString('es-PE', { hour12: false });

        const punto: PuntoHistorico = {
          hora: etiquetaHora,
          memoria: Math.round((datos.aplicacion.memoriaUsada / 1024 / 1024) * 10) / 10,
          cpu: Math.round(datos.aplicacion.cpu * 1000) / 10,
          conexiones: datos.basedatos.conexionesActivas,
          peticiones: previo
            ? Math.max(0, datos.http.peticionesTotales - previo.peticionesAcumuladas)
            : 0,
          errores: previo
            ? Math.max(0, datos.http.errores5xx - previo.erroresAcumulados)
            : 0,
          latencia: Math.round(datos.http.latenciaPromedioMs * 10) / 10,
          peticionesAcumuladas: datos.http.peticionesTotales,
          erroresAcumulados: datos.http.errores5xx,
        };

        return [...anterior, punto].slice(-MAX_PUNTOS);
      });
    } catch {
      setError('No se pudo obtener el resumen de monitoreo. Verifica que el backend esté disponible.');
    } finally {
      setLoading(false);
      setActualizando(false);
    }
  }, []);

  useEffect(() => {
    void cargar();
  }, [cargar]);

  useEffect(() => {
    if (!auto) return;
    const id = window.setInterval(() => void cargar(), INTERVALO_MS);
    return () => window.clearInterval(id);
  }, [auto, cargar]);

  const gridColor = theme === 'dark' ? '#1e293b' : '#e2e8f0';
  const axisTick = { fill: '#94a3b8', fontSize: 11 };
  const tooltipStyle = useMemo(
    () => ({
      backgroundColor: theme === 'dark' ? '#0f172a' : '#ffffff',
      border: `1px solid ${theme === 'dark' ? '#334155' : '#e2e8f0'}`,
      borderRadius: 12,
      color: theme === 'dark' ? '#e2e8f0' : '#0f172a',
      fontSize: 12,
    }),
    [theme],
  );

  const estado = resumen?.estado ?? 'DESCONOCIDO';
  const aplicacion = resumen?.aplicacion;
  const baseDatos = resumen?.basedatos;
  const http = resumen?.http;
  const componentes = Object.entries(resumen?.componentes ?? {});
  const memoriaPct =
    aplicacion && aplicacion.memoriaMaxima > 0
      ? (aplicacion.memoriaUsada / aplicacion.memoriaMaxima) * 100
      : 0;
  const cpuPct = (aplicacion?.cpu ?? 0) * 100;
  const tonoMemoria: TonoMetrica = memoriaPct >= 85 ? 'red' : memoriaPct >= 70 ? 'amber' : 'blue';
  const tonoCpu: TonoMetrica = cpuPct >= 85 ? 'red' : cpuPct >= 70 ? 'amber' : 'blue';

  return (
    <div className="space-y-6">
      <EncabezadoModulo
        eyebrow="Administración"
        title="Monitoreo"
        description="Salud del sistema, rendimiento del backend y conexiones a base de datos en tiempo real."
        icon={Gauge}
        actions={
          <>
            <button
              type="button"
              onClick={() => void cargar()}
              disabled={actualizando}
              className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-sm font-semibold text-slate-700 transition hover:border-blue-200 hover:text-blue-700 disabled:cursor-not-allowed disabled:opacity-60 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:border-blue-500/40 dark:hover:text-blue-300"
            >
              <RefreshCw size={16} className={actualizando ? 'animate-spin' : ''} />
              Actualizar
            </button>
            <button
              type="button"
              onClick={() => setAuto((valor) => !valor)}
              className={cn(
                'inline-flex items-center gap-2 rounded-xl px-3.5 py-2 text-sm font-semibold transition',
                auto
                  ? 'bg-blue-600 text-white shadow-sm shadow-blue-600/20 hover:bg-blue-700'
                  : 'border border-slate-200 bg-white text-slate-700 hover:border-blue-200 hover:text-blue-700 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200',
              )}
              aria-pressed={auto}
            >
              <Activity size={16} />
              {auto ? 'Auto: 10 s' : 'Auto: pausado'}
            </button>
          </>
        }
        meta={
          <>
            <span className="rounded-full bg-slate-100 px-2.5 py-1 text-[11px] font-semibold text-slate-500 dark:bg-slate-800 dark:text-slate-400">
              Última actualización: {ultimaActualizacion ? ultimaActualizacion.toLocaleTimeString('es-PE') : '—'}
            </span>
            <span className="rounded-full bg-slate-100 px-2.5 py-1 text-[11px] font-semibold text-slate-500 dark:bg-slate-800 dark:text-slate-400">
              Historial: últimos 5 minutos
            </span>
          </>
        }
      />

      {error && (
        <div className="flex items-start gap-3 rounded-2xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-800 dark:border-amber-500/30 dark:bg-amber-500/10 dark:text-amber-200">
          <AlertTriangle size={18} className="mt-0.5 shrink-0" />
          <p>{error}</p>
        </div>
      )}

      {loading && !resumen ? (
        <div className="flex min-h-64 items-center justify-center rounded-3xl border border-slate-200 bg-white dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center gap-3 text-sm font-medium text-slate-500 dark:text-slate-400">
            <RefreshCw size={18} className="animate-spin" />
            Cargando métricas del sistema…
          </div>
        </div>
      ) : (
        <>
          <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
            <TarjetaMetrica
              label="Estado del backend"
              value={estado}
              icon={estado === 'UP' ? Server : WifiOff}
              tone={tonoEstado(estado)}
              hint="Actuator"
            />
            <TarjetaMetrica
              label="Uptime"
              value={formatearUptime(aplicacion?.uptimeSegundos ?? 0)}
              icon={Clock3}
              tone="blue"
              hint="JVM"
            />
            <TarjetaMetrica
              label="CPU del sistema"
              value={`${cpuPct.toFixed(1)} %`}
              icon={Cpu}
              tone={tonoCpu}
              hint="Promedio"
            />
            <TarjetaMetrica
              label="Memoria heap"
              value={`${formatearBytes(aplicacion?.memoriaUsada ?? 0)} / ${formatearBytes(aplicacion?.memoriaMaxima ?? 0)}`}
              icon={MemoryStick}
              tone={tonoMemoria}
              hint={`${memoriaPct.toFixed(0)} %`}
            />
            <TarjetaMetrica
              label="Conexiones a BD"
              value={`${formatearNumero(baseDatos?.conexionesActivas ?? 0)} / ${formatearNumero(baseDatos?.conexionesMaximas ?? 0)}`}
              icon={Database}
              tone={
                baseDatos && baseDatos.conexionesMaximas > 0 && baseDatos.conexionesActivas / baseDatos.conexionesMaximas >= 0.8
                  ? 'amber'
                  : 'blue'
              }
              hint="Activas / máximas"
            />
            <TarjetaMetrica
              label="Peticiones acumuladas"
              value={formatearNumero(http?.peticionesTotales ?? 0)}
              icon={Activity}
              tone="blue"
              hint="Desde el arranque"
            />
            <TarjetaMetrica
              label="Errores 5xx"
              value={formatearNumero(http?.errores5xx ?? 0)}
              icon={http?.errores5xx ? XCircle : CheckCircle2}
              tone={http?.errores5xx ? 'red' : 'emerald'}
              hint="Acumulados"
            />
            <TarjetaMetrica
              label="Latencia promedio"
              value={`${(http?.latenciaPromedioMs ?? 0).toFixed(0)} ms`}
              icon={Timer}
              tone="slate"
              hint={`Máx. ${(http?.latenciaMaximaMs ?? 0).toFixed(0)} ms`}
            />
          </div>

          <div className="grid gap-4 xl:grid-cols-2">
            <TarjetaGrafico
              titulo="Memoria heap"
              descripcion="Consumo de memoria de la JVM en MB."
              icon={MemoryStick}
            >
              <div className="h-64">
                <ResponsiveContainer width="100%" height="100%">
                  <AreaChart data={historico} margin={{ top: 5, right: 10, bottom: 0, left: 0 }}>
                    <defs>
                      <linearGradient id="heapFill" x1="0" y1="0" x2="0" y2="1">
                        <stop offset="5%" stopColor="#3b82f6" stopOpacity={0.35} />
                        <stop offset="95%" stopColor="#3b82f6" stopOpacity={0} />
                      </linearGradient>
                    </defs>
                    <CartesianGrid strokeDasharray="3 3" vertical={false} stroke={gridColor} />
                    <XAxis dataKey="hora" axisLine={false} tickLine={false} tick={axisTick} minTickGap={24} />
                    <YAxis axisLine={false} tickLine={false} tick={axisTick} width={46} unit=" MB" />
                    <Tooltip contentStyle={tooltipStyle} />
                    <Area type="monotone" dataKey="memoria" name="Heap (MB)" stroke="#3b82f6" strokeWidth={2.5} fill="url(#heapFill)" />
                  </AreaChart>
                </ResponsiveContainer>
              </div>
            </TarjetaGrafico>

            <TarjetaGrafico
              titulo="Peticiones y errores"
              descripcion="Peticiones atendidas y errores 5xx por intervalo."
              icon={TrendingUp}
            >
              <div className="h-64">
                <ResponsiveContainer width="100%" height="100%">
                  <LineChart data={historico} margin={{ top: 5, right: 10, bottom: 0, left: 0 }}>
                    <CartesianGrid strokeDasharray="3 3" vertical={false} stroke={gridColor} />
                    <XAxis dataKey="hora" axisLine={false} tickLine={false} tick={axisTick} minTickGap={24} />
                    <YAxis axisLine={false} tickLine={false} tick={axisTick} width={34} allowDecimals={false} />
                    <Tooltip contentStyle={tooltipStyle} />
                    <Legend wrapperStyle={{ fontSize: 12 }} />
                    <Line type="monotone" dataKey="peticiones" name="Peticiones" stroke="#3b82f6" strokeWidth={2.5} dot={false} />
                    <Line type="monotone" dataKey="errores" name="Errores 5xx" stroke="#ef4444" strokeWidth={2.5} dot={false} />
                  </LineChart>
                </ResponsiveContainer>
              </div>
            </TarjetaGrafico>

            <TarjetaGrafico
              titulo="Conexiones a base de datos"
              descripcion="Conexiones activas del pool HikariCP."
              icon={Database}
            >
              <div className="h-64">
                <ResponsiveContainer width="100%" height="100%">
                  <LineChart data={historico} margin={{ top: 5, right: 10, bottom: 0, left: 0 }}>
                    <CartesianGrid strokeDasharray="3 3" vertical={false} stroke={gridColor} />
                    <XAxis dataKey="hora" axisLine={false} tickLine={false} tick={axisTick} minTickGap={24} />
                    <YAxis axisLine={false} tickLine={false} tick={axisTick} width={34} allowDecimals={false} />
                    <Tooltip contentStyle={tooltipStyle} />
                    <Line type="monotone" dataKey="conexiones" name="Activas" stroke="#06b6d4" strokeWidth={2.5} dot={false} />
                  </LineChart>
                </ResponsiveContainer>
              </div>
            </TarjetaGrafico>

            <TarjetaGrafico
              titulo="Latencia promedio"
              descripcion="Tiempo promedio de respuesta HTTP en milisegundos."
              icon={Timer}
            >
              <div className="h-64">
                <ResponsiveContainer width="100%" height="100%">
                  <AreaChart data={historico} margin={{ top: 5, right: 10, bottom: 0, left: 0 }}>
                    <defs>
                      <linearGradient id="latenciaFill" x1="0" y1="0" x2="0" y2="1">
                        <stop offset="5%" stopColor="#10b981" stopOpacity={0.35} />
                        <stop offset="95%" stopColor="#10b981" stopOpacity={0} />
                      </linearGradient>
                    </defs>
                    <CartesianGrid strokeDasharray="3 3" vertical={false} stroke={gridColor} />
                    <XAxis dataKey="hora" axisLine={false} tickLine={false} tick={axisTick} minTickGap={24} />
                    <YAxis axisLine={false} tickLine={false} tick={axisTick} width={46} unit=" ms" />
                    <Tooltip contentStyle={tooltipStyle} />
                    <Area type="monotone" dataKey="latencia" name="Latencia (ms)" stroke="#10b981" strokeWidth={2.5} fill="url(#latenciaFill)" />
                  </AreaChart>
                </ResponsiveContainer>
              </div>
            </TarjetaGrafico>
          </div>

          <section className={panel}>
            <div className="mb-4 flex items-center gap-3">
              <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-emerald-50 text-emerald-600 dark:bg-emerald-500/15 dark:text-emerald-300">
                <HardDrive size={17} />
              </div>
              <div>
                <h2 className="text-sm font-semibold text-slate-900 dark:text-white">Componentes de salud</h2>
                <p className="mt-0.5 text-xs text-slate-500 dark:text-slate-400">
                  Estado de base de datos, disco y directorio de uploads.
                </p>
              </div>
            </div>
            {componentes.length === 0 ? (
              <p className="text-sm text-slate-500 dark:text-slate-400">
                El backend no reportó componentes de salud detallados.
              </p>
            ) : (
              <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
                {componentes.map(([nombre, estadoComponente]) => {
                  const up = estadoComponente === 'UP';
                  return (
                    <div
                      key={nombre}
                      className="flex items-center justify-between gap-3 rounded-xl border border-slate-200 px-3.5 py-3 dark:border-slate-700"
                    >
                      <div className="min-w-0">
                        <p className="truncate text-sm font-semibold text-slate-800 dark:text-slate-100">
                          {etiquetaComponente(nombre)}
                        </p>
                        <p className="mt-0.5 truncate text-[11px] text-slate-400 dark:text-slate-500">{nombre}</p>
                      </div>
                      <span
                        className={cn(
                          'inline-flex shrink-0 items-center gap-1.5 rounded-full px-2.5 py-1 text-[11px] font-bold',
                          up
                            ? 'bg-emerald-50 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-300'
                            : 'bg-red-50 text-red-700 dark:bg-red-500/15 dark:text-red-300',
                        )}
                      >
                        {up ? <CheckCircle2 size={13} /> : <XCircle size={13} />}
                        {estadoComponente}
                      </span>
                    </div>
                  );
                })}
              </div>
            )}
          </section>
        </>
      )}
    </div>
  );
}
