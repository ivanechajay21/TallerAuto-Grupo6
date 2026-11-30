import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Search,
  RefreshCw,
  Eye,
  FileText,
  Car,
  Gauge,
  Camera,
  X,
  PackageCheck,
  Wrench,
  ClipboardList,
  CircleCheck,
  CircleDashed,
  SlidersHorizontal,
  UserRound,
  Fuel,
  Images,
  ShieldCheck,
  Clock,
  AlertCircle,
  Pencil,
  Ban,
} from 'lucide-react';
import { cn } from '../lib/utilidades';
import {
  getAllReceptions,
  emitOrderFromReception,
  updateReception,
  annulReception,
  deliverReception,
} from '../servicios/recepcionServicio';
import type { Reception, UpdateReceptionRequest } from '../servicios/recepcionServicio';
import { useToast } from './interfaz/Avisos';
import Modal from './interfaz/Modal';
import ConfirmDialog from './interfaz/DialogoConfirmacion';
import { usePermissions } from '../contexto/ContextoPermisos';
import usePagination from '../hooks/usePaginacion';
import Pagination from './interfaz/Paginacion';

const RECEP_STATUS: Record<string, { label: string; cls: string }> = {
  RECIBIDO: { label: 'Recibido', cls: 'bg-blue-50 text-blue-700 dark:bg-blue-500/15 dark:text-blue-400' },
  CON_ORDEN: { label: 'Con orden', cls: 'bg-blue-50 text-blue-700 dark:bg-blue-500/15 dark:text-blue-400' },
  ENTREGADO: { label: 'Entregado', cls: 'bg-emerald-50 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-400' },
  ANULADA: { label: 'Anulada', cls: 'bg-red-50 text-red-700 dark:bg-red-500/15 dark:text-red-400' },
};

const FUEL_LEVELS = ['Tanque lleno', '3/4', '1/2', '1/4', 'Reserva', 'Vacío'];

const PHOTO_LABELS: Record<string, string> = {
  FRONT: 'Frente',
  REAR: 'Parte trasera',
  LEFT: 'Lado izquierdo',
  RIGHT: 'Lado derecho',
  INTERIOR: 'Interior',
  ENGINE: 'Motor',
  OTHER: 'Otra',
};

const formatDate = (iso: string) =>
  new Date(iso).toLocaleDateString('es-ES', { day: 'numeric', month: 'short', year: 'numeric' });

const formatTime = (iso: string) =>
  new Date(iso).toLocaleTimeString('es-PE', { hour: '2-digit', minute: '2-digit' });

type RecepStatusFilter = 'TODAS' | 'RECIBIDO' | 'CON_ORDEN' | 'ENTREGADO' | 'ANULADA';

export default function ReceptionList() {
  const toast = useToast();
  const { hasPermission } = usePermissions();
  const canCreateOrder = hasPermission('RECEPCION:CREAR');
  const canEdit = hasPermission('RECEPCION:EDITAR');
  const canAnnul = hasPermission('RECEPCION:CAMBIAR_ESTADO');
  const canDeliver = hasPermission('RECEPCION:CAMBIAR_ESTADO');
  const [receptions, setReceptions] = useState<Reception[]>([]);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<RecepStatusFilter>('TODAS');
  const [emittingId, setEmittingId] = useState<number | null>(null);
  const [detail, setDetail] = useState<Reception | null>(null);
  const [editing, setEditing] = useState<Reception | null>(null);
  const [annulling, setAnnulling] = useState<Reception | null>(null);
  const [annulBusy, setAnnulBusy] = useState(false);
  const [delivering, setDelivering] = useState<Reception | null>(null);
  const [deliverBusy, setDeliverBusy] = useState(false);

  const fetchReceptions = useCallback(async () => {
    setLoading(true);
    try {
      setReceptions(await getAllReceptions());
    } catch {
      toast.error('Error', 'No se pudieron cargar las recepciones.');
    } finally {
      setLoading(false);
    }
  }, [toast]);

  useEffect(() => {
    fetchReceptions();
  }, [fetchReceptions]);

  const stats = useMemo(
    () => ({
      total: receptions.length,
      received: receptions.filter((r) => r.status === 'RECIBIDO').length,
      withOrder: receptions.filter((r) => r.status === 'CON_ORDEN').length,
      delivered: receptions.filter((r) => r.status === 'ENTREGADO').length,
    }),
    [receptions]
  );

  const filtered = useMemo(() => {
    const q = search.toLowerCase().trim();
    return receptions.filter((r) => {
      if (statusFilter !== 'TODAS' && r.status !== statusFilter) return false;
      if (!q) return true;
      return (
        r.code.toLowerCase().includes(q) ||
        r.vehicle.plate.toLowerCase().includes(q) ||
        `${r.vehicle.brand} ${r.vehicle.model}`.toLowerCase().includes(q) ||
        (r.vehicle.customer
          ? `${r.vehicle.customer.firstName} ${r.vehicle.customer.lastName}`.toLowerCase().includes(q)
          : false) ||
        (r.workOrderNumber || '').toLowerCase().includes(q)
      );
    });
  }, [receptions, search, statusFilter]);

  const pag = usePagination(filtered, 10);

  const statCards = [
    { key: 'TODAS' as RecepStatusFilter, label: 'Recepciones', value: stats.total, icon: ClipboardList, tone: 'blue' },
    { key: 'RECIBIDO' as RecepStatusFilter, label: 'Recibidas', value: stats.received, icon: CircleDashed, tone: 'amber' },
    { key: 'CON_ORDEN' as RecepStatusFilter, label: 'Con orden', value: stats.withOrder, icon: FileText, tone: 'violet' },
    { key: 'ENTREGADO' as RecepStatusFilter, label: 'Entregadas', value: stats.delivered, icon: CircleCheck, tone: 'emerald' },
  ] as const;

  const toneClasses: Record<string, string> = {
    blue: 'bg-blue-50 text-blue-600 dark:bg-blue-500/15 dark:text-blue-300',
    amber: 'bg-amber-50 text-amber-600 dark:bg-amber-500/15 dark:text-amber-300',
    violet: 'bg-blue-50 text-blue-600 dark:bg-blue-500/15 dark:text-blue-300',
    emerald: 'bg-emerald-50 text-emerald-600 dark:bg-emerald-500/15 dark:text-emerald-300',
  };

  const handleEmit = async (r: Reception) => {
    setEmittingId(r.id);
    try {
      const result = await emitOrderFromReception(r.id);
      toast.success('Orden emitida', `Orden ${result.orderNumber} creada correctamente.`);
      await fetchReceptions();
    } catch (err: any) {
      toast.error('Error', err?.response?.data?.message || 'No se pudo emitir la orden de trabajo.');
    } finally {
      setEmittingId(null);
    }
  };

  const handleAnnul = async () => {
    if (!annulling) return;
    setAnnulBusy(true);
    try {
      await annulReception(annulling.id);
      toast.success('Recepción anulada', `La recepción ${annulling.code} quedó anulada.`);
      setAnnulling(null);
      await fetchReceptions();
    } catch (err: any) {
      toast.error('Error', err?.response?.data?.message || 'No se pudo anular la recepción.');
    } finally {
      setAnnulBusy(false);
    }
  };

  const handleDeliver = async () => {
    if (!delivering) return;
    setDeliverBusy(true);
    try {
      await deliverReception(delivering.id);
      toast.success('Vehículo entregado', `La recepción ${delivering.code} quedó entregada.`);
      setDelivering(null);
      await fetchReceptions();
    } catch (err: any) {
      toast.error(
        'No se pudo entregar',
        err?.response?.data?.message || 'No se pudo registrar la entrega del vehículo.'
      );
    } finally {
      setDeliverBusy(false);
    }
  };

  const renderActions = (r: Reception) => {
    const open = !r.workOrderNumber && r.status !== 'ANULADA';
    const canEmit = open && canCreateOrder;
    const canEditRow = open && canEdit;
    const canAnnulRow = open && canAnnul;
    return (
      <div className="flex flex-wrap items-center justify-end gap-1.5">
        <button
          onClick={() => setDetail(r)}
          className="rounded-lg p-2 text-slate-400 transition hover:bg-blue-50 hover:text-blue-600 dark:text-slate-500 dark:hover:bg-blue-500/10 dark:hover:text-blue-400"
          title="Ver detalle de la recepción"
          aria-label={`Ver detalle de ${r.code}`}
        >
          <Eye size={16} />
        </button>
        {canDeliver && r.status === 'CON_ORDEN' && (
          <button
            onClick={() => setDelivering(r)}
            className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-600 px-3 py-2 text-xs font-semibold text-white shadow-sm transition hover:bg-emerald-500"
            title="Registrar entrega del vehículo"
            aria-label={`Entregar ${r.code}`}
          >
            <PackageCheck size={13} /> Entregar
          </button>
        )}
        {canEditRow && (
          <button
            onClick={() => setEditing(r)}
            className="rounded-lg p-2 text-slate-400 transition hover:bg-amber-50 hover:text-amber-600 dark:text-slate-500 dark:hover:bg-amber-500/10 dark:hover:text-amber-400"
            title="Editar datos de la recepción"
            aria-label={`Editar ${r.code}`}
          >
            <Pencil size={16} />
          </button>
        )}
        {canAnnulRow && (
          <button
            onClick={() => setAnnulling(r)}
            className="rounded-lg p-2 text-slate-400 transition hover:bg-red-50 hover:text-red-600 dark:text-slate-500 dark:hover:bg-red-500/10 dark:hover:text-red-400"
            title="Anular recepción"
            aria-label={`Anular ${r.code}`}
          >
            <Ban size={16} />
          </button>
        )}
        {canEmit ? (
          <button
            onClick={() => handleEmit(r)}
            disabled={emittingId === r.id}
            className="inline-flex items-center gap-1.5 rounded-lg bg-gradient-to-r from-blue-600 to-blue-500 px-3 py-2 text-xs font-semibold text-white shadow-sm transition hover:from-blue-500 hover:to-blue-500 disabled:opacity-60"
            title="Emitir orden de trabajo"
          >
            {emittingId === r.id ? (
              <svg className="h-3.5 w-3.5 animate-spin" viewBox="0 0 24 24" fill="none">
                <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" />
                <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z" />
              </svg>
            ) : (
              <FileText size={13} />
            )}
            Emitir orden
          </button>
        ) : r.workOrderNumber ? (
          <span className="rounded-lg bg-slate-100 px-2.5 py-2 text-[11px] font-medium text-slate-500 dark:bg-slate-800 dark:text-slate-400">
            Orden emitida
          </span>
        ) : null}
      </div>
    );
  };

  return (
    <div className="space-y-4">
      <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
        {statCards.map((card) => (
          <button
            key={card.key}
            type="button"
            onClick={() => setStatusFilter(card.key)}
            className={cn(
              'rounded-2xl border bg-white p-3.5 text-left shadow-sm transition hover:-translate-y-0.5 hover:shadow-md dark:bg-slate-900 sm:p-4',
              statusFilter === card.key
                ? 'border-blue-300 ring-2 ring-blue-500/15 dark:border-blue-500/50'
                : 'border-slate-200 dark:border-slate-700'
            )}
          >
            <div className={cn('flex h-8 w-8 items-center justify-center rounded-xl sm:h-9 sm:w-9', toneClasses[card.tone])}>
              <card.icon size={17} />
            </div>
            <p className="mt-2 text-lg font-bold tabular-nums text-slate-900 dark:text-white sm:mt-3 sm:text-xl">{card.value}</p>
            <p className="text-xs text-slate-500 dark:text-slate-400">{card.label}</p>
          </button>
        ))}
      </div>

      <div className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm dark:border-slate-700 dark:bg-slate-900">
        <div className="space-y-3 border-b border-slate-200 p-4 dark:border-slate-700">
          <div className="flex flex-col gap-3 lg:flex-row lg:items-center lg:justify-between">
            <div className="relative w-full lg:max-w-md">
              <div className="pointer-events-none absolute inset-y-0 left-0 flex items-center pl-3">
                <Search className="h-4 w-4 text-slate-400 dark:text-slate-500" />
              </div>
              <input
                type="text"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                className="block w-full rounded-xl border border-slate-300 bg-white py-2.5 pl-10 pr-10 text-sm text-slate-900 outline-none transition placeholder:text-slate-400 focus:border-blue-600 focus:ring-2 focus:ring-blue-600/20 dark:border-slate-600 dark:bg-slate-900 dark:text-white dark:placeholder:text-slate-500"
                placeholder="Buscar por código, placa o cliente..."
              />
              {search && (
                <button
                  type="button"
                  onClick={() => setSearch('')}
                  className="absolute inset-y-0 right-2 my-auto flex h-7 w-7 items-center justify-center rounded-lg text-slate-400 transition hover:bg-slate-100 hover:text-slate-600 dark:hover:bg-slate-800"
                  aria-label="Limpiar búsqueda"
                >
                  <X size={15} />
                </button>
              )}
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <span className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wide text-slate-400 dark:text-slate-500">
                <SlidersHorizontal size={13} /> Filtrar
              </span>
              {(
                [
                  ['TODAS', 'Todas'],
                  ['RECIBIDO', 'Recibidas'],
                  ['CON_ORDEN', 'Con orden'],
                  ['ENTREGADO', 'Entregadas'],
                  ['ANULADA', 'Anuladas'],
                ] as const
              ).map(([key, label]) => (
                <button
                  key={key}
                  type="button"
                  onClick={() => setStatusFilter(key)}
                  className={cn(
                    'rounded-full px-3 py-1.5 text-xs font-semibold transition',
                    statusFilter === key
                      ? 'bg-blue-600 text-white shadow-sm shadow-blue-600/20 dark:bg-blue-500 dark:text-white'
                      : 'bg-slate-100 text-slate-600 hover:bg-slate-200 dark:bg-slate-800 dark:text-slate-300 dark:hover:bg-slate-700'
                  )}
                >
                  {label}
                </button>
              ))}
              <span className="text-sm font-medium tabular-nums text-slate-500 dark:text-slate-400">
                {filtered.length} {filtered.length === 1 ? 'recepción' : 'recepciones'}
              </span>
              <button
                onClick={fetchReceptions}
                disabled={loading}
                className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm font-medium text-slate-600 transition hover:bg-slate-50 disabled:opacity-60 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-300 dark:hover:bg-slate-800/40"
              >
                <RefreshCw size={14} className={cn(loading && 'animate-spin')} /> Actualizar
              </button>
            </div>
          </div>
        </div>

        {loading ? (
          <div className="space-y-3 p-5">
            {Array.from({ length: 4 }).map((_, i) => (
              <div key={i} className="h-16 animate-pulse rounded-xl bg-slate-100 dark:bg-slate-800" />
            ))}
          </div>
        ) : filtered.length === 0 ? (
          <div className="m-5 flex flex-col items-center justify-center rounded-2xl border border-dashed border-slate-200 bg-slate-50/50 px-5 py-14 text-center dark:border-slate-700 dark:bg-slate-800/20">
            <span className="mb-3 flex h-12 w-12 items-center justify-center rounded-full bg-white text-slate-400 shadow-sm dark:bg-slate-900 dark:text-slate-500">
              <ClipboardList size={24} />
            </span>
            <p className="text-sm font-semibold text-slate-700 dark:text-slate-200">
              {search || statusFilter !== 'TODAS'
                ? 'No se encontraron recepciones con los filtros seleccionados.'
                : 'Aún no hay recepciones registradas.'}
            </p>
            <p className="mt-1 max-w-sm text-xs leading-relaxed text-slate-400 dark:text-slate-500">
              {search || statusFilter !== 'TODAS'
                ? 'Ajusta la búsqueda o los filtros para ver más recepciones.'
                : 'Las recepciones de vehículos aparecerán aquí al registrarse.'}
            </p>
          </div>
        ) : (
          <>
            {/* Tarjetas móvil / tablet */}
            <div className="divide-y divide-slate-100 dark:divide-slate-800 lg:hidden">
              {pag.pageItems.map((r) => {
                const st = RECEP_STATUS[r.status] || {
                  label: r.status,
                  cls: 'bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300',
                };
                return (
                  <article key={r.id} className="p-4">
                    <div className="flex items-start justify-between gap-2">
                      <div>
                        <p className="font-mono text-sm font-bold text-slate-900 dark:text-white">{r.code}</p>
                        <p className="text-[11px] text-slate-400 dark:text-slate-500">
                          {formatDate(r.receptionDate)} · {formatTime(r.receptionDate)}
                        </p>
                      </div>
                      <span className={cn('rounded-full px-2.5 py-1 text-[11px] font-semibold', st.cls)}>{st.label}</span>
                    </div>

                    <div className="mt-3 flex items-center gap-2.5 rounded-xl bg-slate-50 px-3 py-2.5 dark:bg-slate-800/60">
                      <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-blue-50 text-blue-600 dark:bg-blue-500/15 dark:text-blue-300">
                        <Car size={19} />
                      </div>
                      <div className="min-w-0 flex-1">
                        <p className="truncate text-sm font-semibold text-slate-900 dark:text-white">
                          {r.vehicle.plate} · {r.vehicle.brand} {r.vehicle.model}
                        </p>
                        <p className="truncate text-xs text-slate-500 dark:text-slate-400">
                          {r.vehicle.customer
                            ? `${r.vehicle.customer.firstName} ${r.vehicle.customer.lastName}`
                            : 'Sin cliente asignado'}
                        </p>
                      </div>
                      {r.mileage != null && (
                        <span className="flex shrink-0 items-center gap-1 text-[11px] font-medium tabular-nums text-slate-500 dark:text-slate-400">
                          <Gauge size={12} /> {r.mileage.toLocaleString('es-ES')} km
                        </span>
                      )}
                    </div>

                    <div className="mt-2 flex flex-wrap items-center gap-2 text-[11px] tabular-nums text-slate-500 dark:text-slate-400">
                      <span className="flex items-center gap-1 rounded-full bg-slate-100 px-2 py-0.5 dark:bg-slate-800">
                        <Camera size={10} /> {r.photos.length} fotos
                      </span>
                      <span className="flex items-center gap-1 rounded-full bg-slate-100 px-2 py-0.5 dark:bg-slate-800">
                        <PackageCheck size={10} /> {r.accessories.length} accesorios
                      </span>
                      {r.damages.length > 0 && (
                        <span className="rounded-full bg-red-50 px-2 py-0.5 font-semibold text-red-600 dark:bg-red-500/10 dark:text-red-400">
                          {r.damages.length} daños
                        </span>
                      )}
                      {r.workOrderNumber && (
                        <Link to="/ordenes-trabajo" className="rounded-full bg-blue-50 px-2 py-0.5 font-semibold text-blue-600 dark:bg-blue-500/10 dark:text-blue-300">
                          {r.workOrderNumber}
                        </Link>
                      )}
                    </div>

                    <div className="mt-3 border-t border-slate-100 pt-3 dark:border-slate-800">
                      {renderActions(r)}
                    </div>
                  </article>
                );
              })}
            </div>

            {/* Tabla escritorio */}
            <div className="hidden overflow-x-auto lg:block">
              <table className="w-full text-left text-sm">
                <thead className="bg-slate-50/80 dark:bg-slate-800/60">
                  <tr className="border-b border-slate-200 dark:border-slate-700">
                    <th scope="col" className="px-4 py-3 text-left text-[11px] font-bold uppercase tracking-[0.08em] text-slate-500 dark:text-slate-400">Recepción</th>
                    <th scope="col" className="px-4 py-3 text-left text-[11px] font-bold uppercase tracking-[0.08em] text-slate-500 dark:text-slate-400">Vehículo</th>
                    <th scope="col" className="px-4 py-3 text-left text-[11px] font-bold uppercase tracking-[0.08em] text-slate-500 dark:text-slate-400">Cliente</th>
                    <th scope="col" className="px-4 py-3 text-right text-[11px] font-bold uppercase tracking-[0.08em] text-slate-500 dark:text-slate-400">Kilometraje</th>
                    <th scope="col" className="px-4 py-3 text-left text-[11px] font-bold uppercase tracking-[0.08em] text-slate-500 dark:text-slate-400">Estado</th>
                    <th scope="col" className="px-4 py-3 text-right text-[11px] font-bold uppercase tracking-[0.08em] text-slate-500 dark:text-slate-400">Acciones</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                  {pag.pageItems.map((r) => {
                    const st = RECEP_STATUS[r.status] || {
                      label: r.status,
                      cls: 'bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300',
                    };
                    return (
                      <tr key={r.id} className="group transition hover:bg-slate-50/70 dark:hover:bg-slate-800/40">
                        <td className="px-4 py-3">
                          <div className="flex items-center gap-2">
                            <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-slate-100 text-slate-500 dark:bg-slate-800 dark:text-slate-400">
                              <ClipboardList size={15} />
                            </span>
                            <div>
                              <p className="font-semibold text-slate-900 dark:text-white">{r.code}</p>
                              <p className="text-xs text-slate-500 dark:text-slate-400">
                                {formatDate(r.receptionDate)} · {formatTime(r.receptionDate)}
                              </p>
                            </div>
                          </div>
                        </td>
                        <td className="px-4 py-3">
                          <p className="flex items-center gap-1.5 font-medium text-slate-900 dark:text-white">
                            <Car size={14} className="text-slate-400 dark:text-slate-500" /> {r.vehicle.plate}
                          </p>
                          <p className="text-xs text-slate-500 dark:text-slate-400">
                            {r.vehicle.brand} {r.vehicle.model}
                            {r.vehicle.year ? ` (${r.vehicle.year})` : ''}
                          </p>
                          <p className="mt-1 flex items-center gap-2 text-[11px] tabular-nums text-slate-400 dark:text-slate-500">
                            <span className="flex items-center gap-1"><Camera size={10} /> {r.photos.length}</span>
                            <span className="flex items-center gap-1"><PackageCheck size={10} /> {r.accessories.length}</span>
                            {r.damages.length > 0 && <span className="font-semibold text-red-500">{r.damages.length} daños</span>}
                          </p>
                        </td>
                        <td className="px-4 py-3 text-slate-600 dark:text-slate-300">
                          {r.vehicle.customer
                            ? `${r.vehicle.customer.firstName} ${r.vehicle.customer.lastName}`
                            : '—'}
                        </td>
                        <td className="px-4 py-3 text-right">
                          {r.mileage != null ? (
                            <span className="flex items-center justify-end gap-1 text-sm tabular-nums text-slate-600 dark:text-slate-300">
                              <Gauge size={13} className="text-slate-400 dark:text-slate-500" />
                              {r.mileage.toLocaleString('es-ES')} km
                            </span>
                          ) : (
                            <span className="text-slate-400 dark:text-slate-500">—</span>
                          )}
                        </td>
                        <td className="px-4 py-3">
                          <span className={cn('rounded-full px-2.5 py-1 text-[11px] font-semibold', st.cls)}>{st.label}</span>
                          {r.workOrderNumber && (
                            <Link
                              to="/ordenes-trabajo"
                              title={`Ver la orden ${r.workOrderNumber} en órdenes de trabajo`}
                              className="mt-1 block text-[11px] font-semibold text-blue-600 hover:underline"
                            >
                              {r.workOrderNumber}
                            </Link>
                          )}
                        </td>
                        <td className="px-4 py-3">
                          {renderActions(r)}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          </>
        )}

        <Pagination
          page={pag.page}
          pageCount={pag.pageCount}
          onChange={pag.setPage}
          total={pag.total}
          from={pag.from}
          to={pag.to}
          itemLabel="recepciones"
        />
      </div>

      {detail && <ReceptionDetailModal reception={detail} onClose={() => setDetail(null)} />}

      {editing && (
        <ReceptionEditModal
          reception={editing}
          onClose={() => setEditing(null)}
          onSaved={fetchReceptions}
        />
      )}

      <ConfirmDialog
        open={annulling !== null}
        title="Anular recepción"
        message={
          annulling
            ? `¿Confirmas la anulación de la recepción ${annulling.code} del vehículo ${annulling.vehicle.plate}? Esta acción no se puede deshacer.`
            : ''
        }
        confirmLabel="Sí, anular"
        busyLabel="Anulando..."
        danger
        busy={annulBusy}
        onConfirm={handleAnnul}
        onCancel={() => !annulBusy && setAnnulling(null)}
      />

      <ConfirmDialog
        open={delivering !== null}
        title="Entregar vehículo"
        message={
          delivering
            ? `¿Confirmas la entrega del vehículo ${delivering.vehicle.plate} de la recepción ${delivering.code}? Si la orden ${delivering.workOrderNumber || ''} está lista, se finalizará y el vehículo quedará entregado.`
            : ''
        }
        confirmLabel="Sí, entregar"
        busyLabel="Entregando..."
        danger={false}
        busy={deliverBusy}
        onConfirm={handleDeliver}
        onCancel={() => !deliverBusy && setDelivering(null)}
      />
    </div>
  );
}

function ReceptionEditModal({
  reception,
  onClose,
  onSaved,
}: {
  reception: Reception;
  onClose: () => void;
  onSaved: () => void | Promise<void>;
}) {
  const toast = useToast();
  const [saving, setSaving] = useState(false);
  const [form, setForm] = useState({
    mileage: reception.mileage != null ? String(reception.mileage) : '',
    fuelLevel: reception.fuelLevel ?? '',
    exteriorState: reception.exteriorState ?? '',
    generalState: reception.generalState ?? '',
    accessories: reception.accessories.join(', '),
    customerSymptoms: reception.customerSymptoms ?? '',
    observations: reception.observations ?? '',
  });

  const inputClass =
    'w-full rounded-xl border border-slate-300 bg-white px-3 py-2.5 text-sm text-slate-900 outline-none transition placeholder:text-slate-400 focus:border-blue-600 focus:ring-2 focus:ring-blue-600/20 dark:border-slate-600 dark:bg-slate-950 dark:text-white dark:placeholder:text-slate-500';
  const labelClass = 'mb-1.5 block text-xs font-semibold text-slate-600 dark:text-slate-300';

  const handleSave = async () => {
    const mileageText = form.mileage.trim();
    const mileage = mileageText === '' ? undefined : Number(mileageText);
    if (mileage !== undefined && (!Number.isFinite(mileage) || mileage < 0)) {
      toast.error('Kilometraje inválido', 'Ingresa un número de kilometraje válido y no negativo.');
      return;
    }

    const payload: UpdateReceptionRequest = {
      mileage,
      fuelLevel: form.fuelLevel,
      exteriorState: form.exteriorState,
      generalState: form.generalState,
      accessories: form.accessories
        .split(',')
        .map((a) => a.trim())
        .filter(Boolean),
      customerSymptoms: form.customerSymptoms,
      observations: form.observations,
    };

    setSaving(true);
    try {
      await updateReception(reception.id, payload);
      toast.success('Recepción actualizada', `Se guardaron los cambios de ${reception.code}.`);
      setSaving(false);
      onClose();
      await onSaved();
    } catch (err: any) {
      toast.error('Error', err?.response?.data?.message || 'No se pudieron guardar los cambios.');
      setSaving(false);
    }
  };

  return (
    <Modal
      title={`Editar recepción ${reception.code}`}
      description={`${reception.vehicle.plate} · ${reception.vehicle.brand} ${reception.vehicle.model}. Solo se editan los datos de inspección.`}
      icon={Pencil}
      size="lg"
      onClose={onClose}
      footer={
        <>
          <button
            type="button"
            onClick={onClose}
            disabled={saving}
            className="rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-semibold text-slate-600 transition hover:bg-slate-50 disabled:opacity-50 dark:border-slate-600 dark:text-slate-300 dark:hover:bg-slate-800"
          >
            Cancelar
          </button>
          <button
            type="button"
            onClick={handleSave}
            disabled={saving}
            className="inline-flex items-center justify-center gap-2 rounded-xl bg-blue-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-blue-500 disabled:cursor-not-allowed disabled:opacity-60"
          >
            {saving && (
              <svg className="h-4 w-4 animate-spin" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" />
                <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z" />
              </svg>
            )}
            {saving ? 'Guardando...' : 'Guardar cambios'}
          </button>
        </>
      }
    >
      <div className="grid gap-4 sm:grid-cols-2">
        <div>
          <label htmlFor="edit-mileage" className={labelClass}>
            Kilometraje (km)
          </label>
          <input
            id="edit-mileage"
            type="number"
            min={0}
            value={form.mileage}
            onChange={(e) => setForm((f) => ({ ...f, mileage: e.target.value }))}
            className={inputClass}
            placeholder="Ej. 45200"
          />
        </div>
        <div>
          <label htmlFor="edit-fuel" className={labelClass}>
            Nivel de combustible
          </label>
          <select
            id="edit-fuel"
            value={form.fuelLevel}
            onChange={(e) => setForm((f) => ({ ...f, fuelLevel: e.target.value }))}
            className={inputClass}
          >
            <option value="">Seleccionar...</option>
            {FUEL_LEVELS.map((f) => (
              <option key={f} value={f}>{f}</option>
            ))}
          </select>
        </div>
        <div>
          <label htmlFor="edit-exterior" className={labelClass}>
            Estado exterior
          </label>
          <input
            id="edit-exterior"
            value={form.exteriorState}
            onChange={(e) => setForm((f) => ({ ...f, exteriorState: e.target.value }))}
            className={inputClass}
            placeholder="Ej. Lavado regular, sin pisos"
            maxLength={2000}
          />
        </div>
        <div>
          <label htmlFor="edit-general" className={labelClass}>
            Estado general
          </label>
          <input
            id="edit-general"
            value={form.generalState}
            onChange={(e) => setForm((f) => ({ ...f, generalState: e.target.value }))}
            className={inputClass}
            placeholder="Ej. Operativo, sin ruidos"
            maxLength={2000}
          />
        </div>
        <div className="sm:col-span-2">
          <label htmlFor="edit-accessories" className={labelClass}>
            Accesorios entregados
          </label>
          <input
            id="edit-accessories"
            value={form.accessories}
            onChange={(e) => setForm((f) => ({ ...f, accessories: e.target.value }))}
            className={inputClass}
            placeholder="Ej. Llave de rueda, Gata, Triángulo (separados por comas)"
          />
          <p className="mt-1 text-[11px] text-slate-400 dark:text-slate-500">
            Separa cada accesorio con una coma. Déjalo vacío para quitar todos.
          </p>
        </div>
        <div className="sm:col-span-2">
          <label htmlFor="edit-symptoms" className={labelClass}>
            Síntomas reportados por el cliente
          </label>
          <textarea
            id="edit-symptoms"
            rows={3}
            value={form.customerSymptoms}
            onChange={(e) => setForm((f) => ({ ...f, customerSymptoms: e.target.value }))}
            className={cn(inputClass, 'resize-none')}
            placeholder="Ej. Ruido al frenar, se enciende la luz del motor..."
            maxLength={2000}
          />
        </div>
        <div className="sm:col-span-2">
          <label htmlFor="edit-observations" className={labelClass}>
            Observaciones
          </label>
          <textarea
            id="edit-observations"
            rows={3}
            value={form.observations}
            onChange={(e) => setForm((f) => ({ ...f, observations: e.target.value }))}
            className={cn(inputClass, 'resize-none')}
            placeholder="Notas internas de la recepción..."
            maxLength={2000}
          />
        </div>
      </div>
    </Modal>
  );
}

function ReceptionDetailModal({ reception: r, onClose }: { reception: Reception; onClose: () => void }) {
  const st = RECEP_STATUS[r.status] || { label: r.status, cls: 'bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300' };
  const [tab, setTab] = useState<'resumen' | 'inspeccion' | 'fotos'>('resumen');
  const [activePhoto, setActivePhoto] = useState<string | null>(r.photos[0]?.photoUrl ?? null);
  const owner = r.vehicle.customer
    ? `${r.vehicle.customer.firstName} ${r.vehicle.customer.lastName}`
    : 'Sin cliente asignado';
  const severities: Record<string, string> = {
    LEVE: 'bg-emerald-50 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-300',
    MODERADO: 'bg-amber-50 text-amber-700 dark:bg-amber-500/15 dark:text-amber-300',
    GRAVE: 'bg-red-50 text-red-700 dark:bg-red-500/15 dark:text-red-300',
  };

  return (
    <Modal
      title={`Recepción ${r.code}`}
      description={`${r.vehicle.plate} · ${r.vehicle.brand} ${r.vehicle.model}${r.vehicle.year ? ` (${r.vehicle.year})` : ''} · ${owner}`}
      icon={Car}
      size="lg"
      onClose={onClose}
      footer={
        <>
          <button
            type="button"
            onClick={onClose}
            className="rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-semibold text-slate-600 transition hover:bg-slate-50 dark:border-slate-600 dark:text-slate-300 dark:hover:bg-slate-800"
          >
            Cerrar
          </button>
          {r.workOrderNumber && (
            <Link
              to="/ordenes-trabajo"
              className="inline-flex items-center justify-center gap-2 rounded-xl bg-blue-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-blue-500"
            >
              <Wrench size={15} /> Ir a la orden
            </Link>
          )}
        </>
      }
    >
      <div className="flex flex-wrap items-center gap-2">
        <span className={cn('rounded-full px-2.5 py-1 text-[11px] font-semibold', st.cls)}>{st.label}</span>
        <span className="flex items-center gap-1 text-xs text-slate-500 dark:text-slate-400">
          <Clock size={12} /> {formatDate(r.receptionDate)} · {formatTime(r.receptionDate)}
        </span>
        {r.workOrderNumber && (
          <Link to="/ordenes-trabajo" className="rounded-full bg-blue-50 px-2.5 py-1 text-[11px] font-semibold text-blue-700 hover:underline dark:bg-blue-500/15 dark:text-blue-300">
            {r.workOrderNumber}
          </Link>
        )}
      </div>

      <div className="mt-4 grid grid-cols-2 gap-2.5 sm:grid-cols-4">
        {[
          { label: 'Kilometraje', value: r.mileage != null ? `${r.mileage.toLocaleString('es-ES')} km` : '—', icon: Gauge },
          { label: 'Combustible', value: r.fuelLevel || '—', icon: Fuel },
          { label: 'Accesorios', value: r.accessories.length, icon: PackageCheck },
          { label: 'Daños', value: r.damages.length, icon: ShieldCheck },
        ].map((item) => (
          <div key={item.label} className="rounded-xl border border-slate-200 bg-slate-50/60 p-3 dark:border-slate-700 dark:bg-slate-800/40">
            <item.icon size={15} className="text-blue-500" />
            <p className="mt-2 truncate text-sm font-bold tabular-nums text-slate-900 dark:text-white">{item.value}</p>
            <p className="text-[11px] uppercase tracking-wide text-slate-400 dark:text-slate-500">{item.label}</p>
          </div>
        ))}
      </div>

      <div className="mt-4 flex gap-1.5 rounded-xl border border-slate-200 bg-slate-50/60 p-1 dark:border-slate-700 dark:bg-slate-800/40">
        {[
          { key: 'resumen' as const, label: 'Resumen', icon: ClipboardList, count: null },
          { key: 'inspeccion' as const, label: 'Inspección', icon: ShieldCheck, count: r.damages.length },
          { key: 'fotos' as const, label: 'Fotografías', icon: Images, count: r.photos.length },
        ].map((item) => (
          <button
            key={item.key}
            type="button"
            onClick={() => setTab(item.key)}
            className={cn(
              'flex flex-1 items-center justify-center gap-1.5 rounded-lg px-3 py-2 text-xs font-semibold transition',
              tab === item.key
                ? 'bg-white text-blue-700 shadow-sm dark:bg-slate-900 dark:text-blue-300'
                : 'text-slate-500 hover:text-slate-700 dark:text-slate-400 dark:hover:text-slate-200'
            )}
          >
            <item.icon size={13} /> {item.label}
            {item.count != null && (
              <span className={cn('rounded-full px-1.5 py-0.5 text-[11px]', tab === item.key ? 'bg-blue-50 text-blue-700 dark:bg-blue-500/15 dark:text-blue-300' : 'bg-slate-200 text-slate-500 dark:bg-slate-700 dark:text-slate-300')}>
                {item.count}
              </span>
            )}
          </button>
        ))}
      </div>

      {tab === 'resumen' && (
        <div className="mt-4 space-y-3">
          <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-700 dark:bg-slate-900">
            <p className="mb-3 flex items-center gap-1.5 text-[11px] font-semibold uppercase tracking-wide text-slate-400 dark:text-slate-500">
              <ClipboardList size={12} /> Datos de recepción
            </p>
            <dl className="grid grid-cols-1 gap-x-6 gap-y-2.5 text-sm sm:grid-cols-2">
              <div className="flex items-center justify-between gap-3">
                <dt className="text-slate-500 dark:text-slate-400">Recibido por</dt>
                <dd className="flex items-center gap-1.5 text-right font-medium text-slate-900 dark:text-white"><UserRound size={13} className="text-slate-400" /> {r.receivedByName || '—'}</dd>
              </div>
              <div className="flex items-center justify-between gap-3">
                <dt className="text-slate-500 dark:text-slate-400">Estado exterior</dt>
                <dd className="text-right font-medium text-slate-900 dark:text-white">{r.exteriorState || '—'}</dd>
              </div>
              <div className="flex items-center justify-between gap-3">
                <dt className="text-slate-500 dark:text-slate-400">Estado general</dt>
                <dd className="text-right font-medium text-slate-900 dark:text-white">{r.generalState || '—'}</dd>
              </div>
              <div className="flex items-center justify-between gap-3">
                <dt className="text-slate-500 dark:text-slate-400">Accesorios</dt>
                <dd className="text-right font-medium text-slate-900 dark:text-white">{r.accessories.length} entregado(s)</dd>
              </div>
            </dl>
          </div>

          <div className="grid gap-3 sm:grid-cols-2">
            <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-700 dark:bg-slate-900">
              <p className="mb-2 flex items-center gap-1.5 text-[11px] font-semibold uppercase tracking-wide text-slate-400 dark:text-slate-500">
                <PackageCheck size={12} /> Accesorios entregados
              </p>
              {r.accessories.length === 0 ? (
                <p className="text-xs text-slate-400 dark:text-slate-500">Sin accesorios registrados.</p>
              ) : (
                <div className="flex flex-wrap gap-1.5">
                  {r.accessories.map((a, i) => (
                    <span key={i} className="rounded-full bg-slate-100 px-2.5 py-1 text-[11px] font-medium text-slate-600 dark:bg-slate-800 dark:text-slate-300">{a}</span>
                  ))}
                </div>
              )}
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-700 dark:bg-slate-900">
              <p className="mb-2 flex items-center gap-1.5 text-[11px] font-semibold uppercase tracking-wide text-slate-400 dark:text-slate-500">
                <AlertCircle size={12} /> Observaciones del cliente
              </p>
              <p className="text-sm italic text-slate-600 dark:text-slate-300">
                {r.customerSymptoms ? `“${r.customerSymptoms}”` : 'Sin síntomas reportados.'}
              </p>
              {r.observations && <p className="mt-2 text-xs text-slate-500 dark:text-slate-400">{r.observations}</p>}
            </div>
          </div>
        </div>
      )}

      {tab === 'inspeccion' && (
        <div className="mt-4">
          {r.damages.length === 0 ? (
            <div className="rounded-2xl border border-dashed border-slate-200 py-12 text-center dark:border-slate-700">
              <ShieldCheck size={28} className="mx-auto mb-2 text-emerald-500" />
              <p className="text-sm font-medium text-slate-600 dark:text-slate-300">Sin daños registrados</p>
              <p className="mt-1 text-xs text-slate-400 dark:text-slate-500">La inspección visual no reportó daños.</p>
            </div>
          ) : (
            <div className="grid gap-2 sm:grid-cols-2">
              {r.damages.map((d) => (
                <div key={d.id} className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-700 dark:bg-slate-900">
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <p className="text-sm font-bold text-slate-900 dark:text-white">{d.zoneLabel}</p>
                      <p className="text-xs text-slate-500 dark:text-slate-400">{d.damageType}</p>
                    </div>
                    <span className={cn('rounded-full px-2 py-0.5 text-[11px] font-semibold', severities[d.severity || 'MODERADO'] || severities.MODERADO)}>
                      {d.severity || 'MODERADO'}
                    </span>
                  </div>
                  {d.description && <p className="mt-2 text-xs text-slate-500 dark:text-slate-400">{d.description}</p>}
                  {d.observation && <p className="mt-1 text-[11px] italic text-slate-400 dark:text-slate-500">{d.observation}</p>}
                </div>
              ))}
            </div>
          )}
        </div>
      )}

      {tab === 'fotos' && (
        <div className="mt-4">
          {r.photos.length === 0 ? (
            <div className="rounded-2xl border border-dashed border-slate-200 py-12 text-center dark:border-slate-700">
              <Images size={28} className="mx-auto mb-2 text-slate-300 dark:text-slate-600" />
              <p className="text-sm font-medium text-slate-600 dark:text-slate-300">Sin fotografías registradas</p>
              <p className="mt-1 text-xs text-slate-400 dark:text-slate-500">Esta recepción no tiene imágenes de inspección.</p>
            </div>
          ) : (
            <>
              {activePhoto && (
                <a href={activePhoto} target="_blank" rel="noreferrer" className="block overflow-hidden rounded-2xl border border-slate-200 bg-slate-100 dark:border-slate-700 dark:bg-slate-800">
                  <img src={activePhoto} alt="Fotografía de inspección" className="max-h-80 w-full object-contain" />
                </a>
              )}
              <div className="mt-3 grid grid-cols-4 gap-2 sm:grid-cols-6">
                {r.photos.map((p) => (
                  <button
                    key={p.id}
                    type="button"
                    onClick={() => setActivePhoto(p.photoUrl)}
                    className={cn(
                      'group relative aspect-square overflow-hidden rounded-xl border-2 bg-slate-100 transition dark:bg-slate-800',
                      activePhoto === p.photoUrl ? 'border-blue-500 ring-2 ring-blue-500/20' : 'border-transparent hover:border-blue-300'
                    )}
                    title={PHOTO_LABELS[p.category] || p.category}
                  >
                    <img src={p.photoUrl} alt={PHOTO_LABELS[p.category] || p.category} loading="lazy" className="h-full w-full object-cover transition group-hover:scale-105" />
                  </button>
                ))}
              </div>
            </>
          )}
        </div>
      )}
    </Modal>
  );
}
