import { useCallback, useEffect, useMemo, useState } from 'react';
import type { ComponentType, ReactNode } from 'react';
import {
  Check,
  ClipboardCheck,
  Lock,
  PackageCheck,
  Pencil,
  Plus,
  RefreshCw,
  ShieldCheck,
  Star,
  Tag,
  Trash2,
  TriangleAlert,
  Truck,
} from 'lucide-react';
import AccionesTabla from './interfaz/AccionesTabla';
import ConfirmDialog from './interfaz/DialogoConfirmacion';
import {
  AvisoFormulario,
  CajaResumen,
  CampoFormulario,
  SeccionFormulario,
  estiloCampo,
} from './interfaz/Formulario';
import Modal from './interfaz/Modal';
import PestanasModulo from './interfaz/PestanasModulo';
import ResponsiveTable from './interfaz/TablaAdaptable';
import type { ResponsiveColumn } from './interfaz/TablaAdaptable';
import SelectorFecha from './interfaz/SelectorFecha';
import { useToast } from './interfaz/Avisos';
import { usePermissions } from '../contexto/ContextoPermisos';
import { cn } from '../lib/utilidades';
import type { Product } from '../servicios/productosServicio';
import type { Supplier } from '../servicios/comprasServicio';
import {
  crearEvaluacion,
  crearIncidencia,
  deleteEvaluation,
  deleteIncident,
  deleteInspection,
  deletePrice,
  guardarPrecio,
  listarEvaluaciones,
  listarIncidencias,
  listarInspecciones,
  listarOfertas,
  listarRecepcionesCompra,
  registrarInspeccion,
  resolverIncidencia,
  updateEvaluation,
  updateInspection,
} from '../servicios/abastecimientoServicio';
import type {
  EvaluacionProveedor,
  IncidenciaCategoria,
  IncidenciaProveedor,
  IncidenciaPrioridad,
  InspeccionRecepcion,
  PrecioProveedor,
  RecepcionCompraResumen,
  ResultadoInspeccion,
} from '../servicios/abastecimientoServicio';

type Seccion = 'incidencias' | 'evaluaciones' | 'precios' | 'inspecciones';

interface CalidadProveedoresProps {
  suppliers: Supplier[];
  products: Product[];
  canViewSuppliers: boolean;
  canViewProducts: boolean;
}

const CATEGORIAS: Array<{ value: IncidenciaCategoria; label: string }> = [
  { value: 'CALIDAD', label: 'Calidad' },
  { value: 'ENTREGA', label: 'Entrega' },
  { value: 'FACTURACION', label: 'Facturación' },
  { value: 'DOCUMENTACION', label: 'Documentación' },
];

const PRIORIDADES: Array<{ value: IncidenciaPrioridad; label: string }> = [
  { value: 'BAJA', label: 'Baja' },
  { value: 'MEDIA', label: 'Media' },
  { value: 'ALTA', label: 'Alta' },
  { value: 'CRITICA', label: 'Crítica' },
];

const RESULTADOS: Array<{ value: ResultadoInspeccion; label: string }> = [
  { value: 'ACEPTADA', label: 'Aceptada' },
  { value: 'OBSERVADA', label: 'Observada' },
  { value: 'RECHAZADA', label: 'Rechazada' },
];

const etiquetaCategoria = (value: string) =>
  CATEGORIAS.find((item) => item.value === value)?.label ?? value;
const etiquetaPrioridad = (value: string) =>
  PRIORIDADES.find((item) => item.value === value)?.label ?? value;
const etiquetaResultado = (value: string) =>
  RESULTADOS.find((item) => item.value === value)?.label ?? value;

const hoy = () => new Date().toISOString().slice(0, 10);
const fecha = (value?: string | null) =>
  value ? new Date(value).toLocaleDateString('es-PE') : '—';
const moneda = (value: number) =>
  Number(value || 0).toLocaleString('es-PE', { style: 'currency', currency: 'PEN' });
const mensajeError = (error: any, fallback: string) =>
  error?.response?.data?.message || error?.message || fallback;

const TONOS: Record<string, string> = {
  slate: 'bg-slate-100 text-slate-600 dark:bg-slate-800 dark:text-slate-300',
  blue: 'bg-blue-50 text-blue-700 dark:bg-blue-500/15 dark:text-blue-300',
  emerald: 'bg-emerald-50 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-300',
  amber: 'bg-amber-50 text-amber-700 dark:bg-amber-500/15 dark:text-amber-300',
  red: 'bg-red-50 text-red-700 dark:bg-red-500/15 dark:text-red-300',
};

function Insignia({ tone = 'slate', children }: { tone?: string; children: ReactNode }) {
  return (
    <span className={cn('rounded-full px-2 py-1 text-[11px] font-bold', TONOS[tone] ?? TONOS.slate)}>
      {children}
    </span>
  );
}

function tonoPrioridad(priority: string) {
  if (priority === 'CRITICA') return 'red';
  if (priority === 'ALTA') return 'amber';
  if (priority === 'MEDIA') return 'blue';
  return 'slate';
}

function tonoResultado(result: string) {
  if (result === 'ACEPTADA') return 'emerald';
  if (result === 'OBSERVADA') return 'amber';
  if (result === 'RECHAZADA') return 'red';
  return 'slate';
}

function AvisoLectura({ permiso, accion }: { permiso: string; accion: string }) {
  return (
    <div className="flex items-start gap-2 border-b border-amber-100 bg-amber-50/70 px-4 py-3 text-xs leading-relaxed text-amber-800 dark:border-amber-500/20 dark:bg-amber-500/10 dark:text-amber-300">
      <Lock size={14} className="mt-0.5 shrink-0" />
      <p>
        Modo solo lectura: necesitas el permiso <strong>{permiso}</strong> para {accion}.
      </p>
    </div>
  );
}

function AvisoDatos({ permiso, detalle }: { permiso: string; detalle: string }) {
  return (
    <div className="flex items-start gap-2 border-b border-slate-100 bg-slate-50 px-4 py-3 text-xs leading-relaxed text-slate-600 dark:border-slate-800 dark:bg-slate-800/40 dark:text-slate-300">
      <TriangleAlert size={14} className="mt-0.5 shrink-0" />
      <p>
        Tu rol no incluye <strong>{permiso}</strong>; {detalle}
      </p>
    </div>
  );
}

function Cargando({ label }: { label: string }) {
  return (
    <div className="space-y-3 p-4" aria-label={label}>
      <div className="h-10 animate-pulse rounded-xl bg-slate-100 dark:bg-slate-800" />
      <div className="h-10 animate-pulse rounded-xl bg-slate-100 dark:bg-slate-800" />
      <div className="h-10 animate-pulse rounded-xl bg-slate-100 dark:bg-slate-800" />
    </div>
  );
}

/**
 * Pestaña «Calidad de proveedores»: incidencias, evaluaciones, precios/ofertas
 * e inspecciones de recepción. Cada sección respeta su propio permiso y degrada
 * a solo lectura cuando el rol no permite escribir.
 */
export default function CalidadProveedores({
  suppliers,
  products,
  canViewSuppliers,
  canViewProducts,
}: CalidadProveedoresProps) {
  const toast = useToast();
  const { hasPermission } = usePermissions();

  const puedeVer = hasPermission('COMPRAS:VER');
  const puedeEditarIncidencias = hasPermission('COMPRAS:EDITAR');
  const puedeAprobar = hasPermission('COMPRAS:APROBAR');
  const puedeRecepcionar = hasPermission('COMPRAS:RECEPCIONAR');

  const [seccion, setSeccion] = useState<Seccion>('incidencias');
  const [guardando, setGuardando] = useState(false);

  // Incidencias
  const [incidencias, setIncidencias] = useState<IncidenciaProveedor[]>([]);
  const [cargandoIncidencias, setCargandoIncidencias] = useState(false);
  const [incidenciaOpen, setIncidenciaOpen] = useState(false);
  const [incidenciaForm, setIncidenciaForm] = useState({
    supplierId: 0,
    category: 'CALIDAD' as IncidenciaCategoria,
    priority: 'MEDIA' as IncidenciaPrioridad,
    description: '',
  });
  const [incidenciaAResolver, setIncidenciaAResolver] = useState<IncidenciaProveedor | null>(null);
  const [incidenciaAEliminar, setIncidenciaAEliminar] = useState<IncidenciaProveedor | null>(null);
  const [resolucion, setResolucion] = useState('');

  // Evaluaciones
  const [evaluacionSupplierId, setEvaluacionSupplierId] = useState(0);
  const [evaluaciones, setEvaluaciones] = useState<EvaluacionProveedor[]>([]);
  const [cargandoEvaluaciones, setCargandoEvaluaciones] = useState(false);
  const [evaluacionOpen, setEvaluacionOpen] = useState(false);
  const [evaluacionEdicion, setEvaluacionEdicion] = useState<EvaluacionProveedor | null>(null);
  const [evaluacionAEliminar, setEvaluacionAEliminar] = useState<EvaluacionProveedor | null>(null);
  const [evaluacionForm, setEvaluacionForm] = useState({
    evaluationDate: hoy(),
    qualityScore: 5,
    deliveryScore: 5,
    serviceScore: 5,
    notes: '',
  });

  // Precios y ofertas
  const [precioSupplierId, setPrecioSupplierId] = useState(0);
  const [precioProductId, setPrecioProductId] = useState(0);
  const [ofertas, setOfertas] = useState<PrecioProveedor[]>([]);
  const [cargandoOfertas, setCargandoOfertas] = useState(false);
  const [precioOpen, setPrecioOpen] = useState(false);
  const [precioAEliminar, setPrecioAEliminar] = useState<PrecioProveedor | null>(null);
  const [precioForm, setPrecioForm] = useState({
    supplierId: 0,
    productId: 0,
    unitPrice: 0,
    minimumQuantity: 1,
    leadTimeDays: 0,
    validFrom: hoy(),
    validUntil: '',
    active: true,
  });

  // Inspecciones
  const [recepciones, setRecepciones] = useState<RecepcionCompraResumen[]>([]);
  const [cargandoRecepciones, setCargandoRecepciones] = useState(false);
  const [recepcionId, setRecepcionId] = useState(0);
  const [inspecciones, setInspecciones] = useState<InspeccionRecepcion[]>([]);
  const [cargandoInspecciones, setCargandoInspecciones] = useState(false);
  const [inspeccionEdicion, setInspeccionEdicion] = useState<InspeccionRecepcion | null>(null);
  const [inspeccionAEliminar, setInspeccionAEliminar] = useState<InspeccionRecepcion | null>(null);
  const [inspeccionEditForm, setInspeccionEditForm] = useState({
    result: 'ACEPTADA' as ResultadoInspeccion,
    acceptedQuantity: 0,
    rejectedQuantity: 0,
    observations: '',
  });
  const [inspeccionForm, setInspeccionForm] = useState({
    productId: 0,
    result: 'ACEPTADA' as ResultadoInspeccion,
    acceptedQuantity: 0,
    rejectedQuantity: 0,
    observations: '',
  });

  // Valores por defecto cuando las listas de apoyo llegan desde la página.
  useEffect(() => {
    if (suppliers.length === 0) return;
    setEvaluacionSupplierId((current) => current || suppliers[0].id);
    setPrecioSupplierId((current) => current || suppliers[0].id);
    setIncidenciaForm((current) => ({ ...current, supplierId: current.supplierId || suppliers[0].id }));
  }, [suppliers]);

  useEffect(() => {
    if (products.length === 0) return;
    setPrecioProductId((current) => current || products[0].id);
  }, [products]);

  async function cargarIncidencias() {
    setCargandoIncidencias(true);
    try {
      setIncidencias(await listarIncidencias());
    } catch (error: any) {
      toast.error('Error', mensajeError(error, 'No se pudieron cargar las incidencias.'));
    } finally {
      setCargandoIncidencias(false);
    }
  }

  async function cargarRecepciones() {
    setCargandoRecepciones(true);
    try {
      const data = await listarRecepcionesCompra();
      setRecepciones(data);
      setRecepcionId((current) => current || data[0]?.id || 0);
    } catch (error: any) {
      toast.error('Error', mensajeError(error, 'No se pudieron cargar las recepciones de compra.'));
    } finally {
      setCargandoRecepciones(false);
    }
  }

  useEffect(() => {
    if (!puedeVer) return;
    void cargarIncidencias();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [puedeVer]);

  // Las recepciones se piden solo al abrir la sección de inspecciones (evita
  // una consulta por orden de compra al montar toda la pestaña).
  useEffect(() => {
    if (!puedeVer || seccion !== 'inspecciones' || recepciones.length > 0) return;
    void cargarRecepciones();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [puedeVer, seccion]);

  useEffect(() => {
    if (!puedeVer || !evaluacionSupplierId) {
      setEvaluaciones([]);
      return;
    }
    let activo = true;
    setCargandoEvaluaciones(true);
    listarEvaluaciones(evaluacionSupplierId)
      .then((data) => {
        if (activo) setEvaluaciones(data);
      })
      .catch((error: any) => {
        if (activo) {
          setEvaluaciones([]);
          toast.error('Error', mensajeError(error, 'No se pudieron cargar las evaluaciones.'));
        }
      })
      .finally(() => {
        if (activo) setCargandoEvaluaciones(false);
      });
    return () => {
      activo = false;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [evaluacionSupplierId, puedeVer]);

  useEffect(() => {
    if (!puedeVer || !precioProductId) {
      setOfertas([]);
      return;
    }
    let activo = true;
    setCargandoOfertas(true);
    listarOfertas(precioProductId)
      .then((data) => {
        if (activo) setOfertas(data);
      })
      .catch((error: any) => {
        if (activo) {
          setOfertas([]);
          toast.error('Error', mensajeError(error, 'No se pudieron cargar las ofertas.'));
        }
      })
      .finally(() => {
        if (activo) setCargandoOfertas(false);
      });
    return () => {
      activo = false;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [precioProductId, puedeVer]);

  useEffect(() => {
    if (!puedeVer || !recepcionId) {
      setInspecciones([]);
      return;
    }
    let activo = true;
    setCargandoInspecciones(true);
    listarInspecciones(recepcionId)
      .then((data) => {
        if (activo) setInspecciones(data);
      })
      .catch((error: any) => {
        if (activo) {
          setInspecciones([]);
          toast.error('Error', mensajeError(error, 'No se pudieron cargar las inspecciones.'));
        }
      })
      .finally(() => {
        if (activo) setCargandoInspecciones(false);
      });
    return () => {
      activo = false;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [recepcionId, puedeVer]);

  const recepcionSeleccionada = recepciones.find((item) => item.id === recepcionId);

  /** Productos de la recepción agrupados (una recepción puede repetir producto). */
  const productosRecepcion = useMemo(() => {
    const mapa = new Map<number, { product: { id: number; code: string; name: string }; quantity: number }>();
    (recepcionSeleccionada?.items ?? []).forEach((item) => {
      if (!item.product) return;
      const anterior = mapa.get(item.product.id);
      mapa.set(item.product.id, {
        product: item.product,
        quantity: (anterior?.quantity ?? 0) + item.quantity,
      });
    });
    return Array.from(mapa.values());
  }, [recepcionSeleccionada]);

  useEffect(() => {
    setInspeccionForm((current) => {
      const sigueDisponible = productosRecepcion.some((item) => item.product.id === current.productId);
      if (sigueDisponible) return current;
      return { ...current, productId: productosRecepcion[0]?.product.id ?? 0 };
    });
  }, [productosRecepcion]);

  /* ------------------------------- acciones ------------------------------- */

  const abrirIncidencia = () => {
    setIncidenciaForm({
      supplierId: suppliers[0]?.id ?? 0,
      category: 'CALIDAD',
      priority: 'MEDIA',
      description: '',
    });
    setIncidenciaOpen(true);
  };

  const guardarIncidencia = async () => {
    if (!incidenciaForm.supplierId) {
      toast.error('Validación', 'Selecciona un proveedor.');
      return;
    }
    if (!incidenciaForm.description.trim()) {
      toast.error('Validación', 'Describe la incidencia.');
      return;
    }
    setGuardando(true);
    try {
      await crearIncidencia(incidenciaForm.supplierId, {
        category: incidenciaForm.category,
        priority: incidenciaForm.priority,
        description: incidenciaForm.description.trim(),
      });
      toast.success('Incidencia registrada', 'Quedó abierta para su seguimiento.');
      setIncidenciaOpen(false);
      await cargarIncidencias();
    } catch (error: any) {
      toast.error('Error', mensajeError(error, 'No se pudo registrar la incidencia.'));
    } finally {
      setGuardando(false);
    }
  };

  const confirmarResolucion = async () => {
    if (!incidenciaAResolver) return;
    if (!resolucion.trim()) {
      toast.error('Validación', 'Escribe cómo se resolvió la incidencia.');
      return;
    }
    setGuardando(true);
    try {
      await resolverIncidencia(incidenciaAResolver.id, resolucion.trim());
      toast.success('Incidencia resuelta');
      setIncidenciaAResolver(null);
      setResolucion('');
      await cargarIncidencias();
    } catch (error: any) {
      toast.error('Error', mensajeError(error, 'No se pudo resolver la incidencia.'));
    } finally {
      setGuardando(false);
    }
  };

  /**
   * Identidad estable: ConfirmDialog vuelve a enfocar su botón cuando cambia
   * `onCancel`, así que no debe recrearse al escribir la resolución.
   */
  const cerrarResolucion = useCallback(() => {
    setIncidenciaAResolver(null);
    setResolucion('');
  }, []);

  const confirmarEliminarIncidencia = async () => {
    if (!incidenciaAEliminar) return;
    setGuardando(true);
    try {
      await deleteIncident(incidenciaAEliminar.id);
      toast.success('Incidencia eliminada');
      setIncidenciaAEliminar(null);
      await cargarIncidencias();
    } catch (error: any) {
      toast.error('Error', mensajeError(error, 'No se pudo eliminar la incidencia.'));
    } finally {
      setGuardando(false);
    }
  };

  const abrirEvaluacion = () => {
    setEvaluacionEdicion(null);
    setEvaluacionForm({
      evaluationDate: hoy(),
      qualityScore: 5,
      deliveryScore: 5,
      serviceScore: 5,
      notes: '',
    });
    setEvaluacionOpen(true);
  };

  const abrirEdicionEvaluacion = (item: EvaluacionProveedor) => {
    setEvaluacionEdicion(item);
    setEvaluacionForm({
      evaluationDate: item.evaluationDate?.slice(0, 10) ?? hoy(),
      qualityScore: item.qualityScore,
      deliveryScore: item.deliveryScore,
      serviceScore: item.serviceScore,
      notes: item.notes ?? '',
    });
    setEvaluacionOpen(true);
  };

  const cerrarEvaluacion = () => {
    setEvaluacionOpen(false);
    setEvaluacionEdicion(null);
  };

  const guardarEvaluacion = async () => {
    const supplierId = evaluacionEdicion?.supplier?.id ?? evaluacionSupplierId;
    if (!supplierId) {
      toast.error('Validación', 'Selecciona un proveedor.');
      return;
    }
    const puntajes = [evaluacionForm.qualityScore, evaluacionForm.deliveryScore, evaluacionForm.serviceScore];
    if (puntajes.some((value) => !Number.isInteger(value) || value < 1 || value > 5)) {
      toast.error('Validación', 'Los puntajes deben ser números enteros entre 1 y 5.');
      return;
    }
    if (!evaluacionForm.evaluationDate) {
      toast.error('Validación', 'Indica la fecha de evaluación.');
      return;
    }
    setGuardando(true);
    try {
      const payload = {
        evaluationDate: evaluacionForm.evaluationDate,
        qualityScore: evaluacionForm.qualityScore,
        deliveryScore: evaluacionForm.deliveryScore,
        serviceScore: evaluacionForm.serviceScore,
        notes: evaluacionForm.notes.trim() || undefined,
      };
      if (evaluacionEdicion) {
        await updateEvaluation(supplierId, evaluacionEdicion.id, payload);
        toast.success('Evaluación actualizada');
      } else {
        await crearEvaluacion(supplierId, payload);
        toast.success('Evaluación registrada');
      }
      cerrarEvaluacion();
      setEvaluaciones(await listarEvaluaciones(supplierId));
    } catch (error: any) {
      toast.error(
        'Error',
        mensajeError(
          error,
          evaluacionEdicion
            ? 'No se pudo actualizar la evaluación.'
            : 'No se pudo registrar la evaluación.',
        ),
      );
    } finally {
      setGuardando(false);
    }
  };

  const confirmarEliminarEvaluacion = async () => {
    if (!evaluacionAEliminar) return;
    setGuardando(true);
    try {
      await deleteEvaluation(evaluacionSupplierId, evaluacionAEliminar.id);
      toast.success('Evaluación eliminada');
      setEvaluacionAEliminar(null);
      setEvaluaciones(await listarEvaluaciones(evaluacionSupplierId));
    } catch (error: any) {
      toast.error('Error', mensajeError(error, 'No se pudo eliminar la evaluación.'));
    } finally {
      setGuardando(false);
    }
  };

  const abrirPrecio = () => {
    const producto = products.find((item) => item.id === precioProductId);
    setPrecioForm({
      supplierId: precioSupplierId || suppliers[0]?.id || 0,
      productId: precioProductId || products[0]?.id || 0,
      unitPrice: producto?.purchasePrice ?? 0,
      minimumQuantity: 1,
      leadTimeDays: 0,
      validFrom: hoy(),
      validUntil: '',
      active: true,
    });
    setPrecioOpen(true);
  };

  const guardarPrecioForm = async () => {
    if (!precioForm.supplierId || !precioForm.productId) {
      toast.error('Validación', 'Selecciona un proveedor y un producto.');
      return;
    }
    if (precioForm.unitPrice <= 0) {
      toast.error('Validación', 'El precio unitario debe ser mayor que cero.');
      return;
    }
    if (precioForm.minimumQuantity < 1) {
      toast.error('Validación', 'La cantidad mínima debe ser al menos 1.');
      return;
    }
    if (precioForm.leadTimeDays < 0) {
      toast.error('Validación', 'El plazo no puede ser negativo.');
      return;
    }
    if (!precioForm.validFrom) {
      toast.error('Validación', 'Indica la fecha de vigencia desde.');
      return;
    }
    if (precioForm.validUntil && precioForm.validUntil < precioForm.validFrom) {
      toast.error('Validación', 'La vigencia hasta no puede ser anterior a la vigencia desde.');
      return;
    }
    setGuardando(true);
    try {
      await guardarPrecio(precioForm.supplierId, precioForm.productId, {
        unitPrice: precioForm.unitPrice,
        minimumQuantity: precioForm.minimumQuantity,
        leadTimeDays: precioForm.leadTimeDays,
        validFrom: precioForm.validFrom,
        validUntil: precioForm.validUntil || null,
        active: precioForm.active,
      });
      toast.success('Precio registrado', 'La oferta quedó actualizada para el producto.');
      setPrecioSupplierId(precioForm.supplierId);
      setPrecioProductId(precioForm.productId);
      setPrecioOpen(false);
      if (precioForm.productId === precioProductId) {
        setOfertas(await listarOfertas(precioForm.productId));
      }
    } catch (error: any) {
      toast.error('Error', mensajeError(error, 'No se pudo guardar el precio.'));
    } finally {
      setGuardando(false);
    }
  };

  const confirmarEliminarPrecio = async () => {
    if (!precioAEliminar?.supplier || !precioAEliminar.product) return;
    setGuardando(true);
    try {
      await deletePrice(precioAEliminar.supplier.id, precioAEliminar.product.id);
      toast.success('Precio dado de baja', 'La oferta dejó de estar vigente.');
      setPrecioAEliminar(null);
      setOfertas(await listarOfertas(precioProductId));
    } catch (error: any) {
      toast.error('Error', mensajeError(error, 'No se pudo dar de baja el precio.'));
    } finally {
      setGuardando(false);
    }
  };

  const guardarInspeccion = async () => {
    if (!recepcionId) {
      toast.error('Validación', 'Selecciona una recepción de compra.');
      return;
    }
    if (!inspeccionForm.productId) {
      toast.error('Validación', 'Selecciona un producto de la recepción.');
      return;
    }
    const aceptadas = Number(inspeccionForm.acceptedQuantity);
    const rechazadas = Number(inspeccionForm.rejectedQuantity);
    if (aceptadas < 0 || rechazadas < 0 || aceptadas + rechazadas < 1) {
      toast.error('Validación', 'Las cantidades no pueden ser negativas y deben sumar al menos 1.');
      return;
    }
    const recibido = productosRecepcion.find(
      (item) => item.product.id === inspeccionForm.productId,
    )?.quantity ?? 0;
    if (aceptadas + rechazadas > recibido) {
      toast.error('Validación', `La cantidad inspeccionada supera la recibida (${recibido}).`);
      return;
    }
    setGuardando(true);
    try {
      await registrarInspeccion(recepcionId, inspeccionForm.productId, {
        result: inspeccionForm.result,
        acceptedQuantity: aceptadas,
        rejectedQuantity: rechazadas,
        observations: inspeccionForm.observations.trim() || undefined,
      });
      toast.success('Inspección registrada');
      setInspeccionForm((current) => ({
        ...current,
        acceptedQuantity: 0,
        rejectedQuantity: 0,
        observations: '',
      }));
      setInspecciones(await listarInspecciones(recepcionId));
    } catch (error: any) {
      toast.error('Error', mensajeError(error, 'No se pudo registrar la inspección.'));
    } finally {
      setGuardando(false);
    }
  };

  const abrirEdicionInspeccion = (item: InspeccionRecepcion) => {
    setInspeccionEdicion(item);
    setInspeccionEditForm({
      result: (item.result as ResultadoInspeccion) ?? 'ACEPTADA',
      acceptedQuantity: item.acceptedQuantity,
      rejectedQuantity: item.rejectedQuantity,
      observations: item.observations ?? '',
    });
  };

  const cerrarEdicionInspeccion = () => {
    setInspeccionEdicion(null);
  };

  const guardarEdicionInspeccion = async () => {
    if (!inspeccionEdicion) return;
    const aceptadas = Number(inspeccionEditForm.acceptedQuantity);
    const rechazadas = Number(inspeccionEditForm.rejectedQuantity);
    if (aceptadas < 0 || rechazadas < 0) {
      toast.error('Validación', 'Las cantidades no pueden ser negativas.');
      return;
    }
    setGuardando(true);
    try {
      await updateInspection(recepcionId, inspeccionEdicion.id, {
        result: inspeccionEditForm.result,
        acceptedQuantity: aceptadas,
        rejectedQuantity: rechazadas,
        observations: inspeccionEditForm.observations.trim() || undefined,
      });
      toast.success('Inspección actualizada');
      setInspeccionEdicion(null);
      setInspecciones(await listarInspecciones(recepcionId));
    } catch (error: any) {
      toast.error('Error', mensajeError(error, 'No se pudo actualizar la inspección.'));
    } finally {
      setGuardando(false);
    }
  };

  const confirmarEliminarInspeccion = async () => {
    if (!inspeccionAEliminar) return;
    setGuardando(true);
    try {
      await deleteInspection(recepcionId, inspeccionAEliminar.id);
      toast.success('Inspección eliminada');
      setInspeccionAEliminar(null);
      setInspecciones(await listarInspecciones(recepcionId));
    } catch (error: any) {
      toast.error('Error', mensajeError(error, 'No se pudo eliminar la inspección.'));
    } finally {
      setGuardando(false);
    }
  };

  /* -------------------------------- columnas ------------------------------- */

  const incidenciaColumns: ResponsiveColumn<IncidenciaProveedor>[] = [
    {
      key: 'supplier',
      header: 'Proveedor',
      render: (item) => (
        <div>
          <p className="font-semibold">{item.supplier?.businessName || '—'}</p>
          <p className="text-xs text-slate-500">{item.purchaseOrder?.code || 'Sin orden asociada'}</p>
        </div>
      ),
    },
    { key: 'category', header: 'Tipo', render: (item) => etiquetaCategoria(item.category) },
    {
      key: 'priority',
      header: 'Severidad',
      render: (item) => (
        <Insignia tone={tonoPrioridad(item.priority)}>{etiquetaPrioridad(item.priority)}</Insignia>
      ),
    },
    {
      key: 'status',
      header: 'Estado',
      render: (item) => (
        <Insignia tone={item.status === 'RESUELTA' ? 'emerald' : 'amber'}>{item.status}</Insignia>
      ),
    },
    { key: 'reportedAt', header: 'Fecha', render: (item) => fecha(item.reportedAt) },
    {
      key: 'description',
      header: 'Descripción',
      hideOnMobile: true,
      render: (item) => (
        <span className="block max-w-[260px] truncate text-xs text-slate-500" title={item.description}>
          {item.description}
        </span>
      ),
    },
    {
      key: 'actions',
      header: '',
      className: 'text-right',
      render: (item) =>
        puedeEditarIncidencias ? (
          <AccionesTabla
            acciones={[
              ...(item.status === 'ABIERTA'
                ? [
                    {
                      label: 'Resolver',
                      icon: Check,
                      tone: 'success' as const,
                      onClick: () => {
                        setIncidenciaAResolver(item);
                        setResolucion('');
                      },
                    },
                  ]
                : []),
              {
                label: 'Eliminar',
                icon: Trash2,
                tone: 'danger' as const,
                onClick: () => setIncidenciaAEliminar(item),
              },
            ]}
          />
        ) : null,
    },
  ];

  const evaluacionColumns: ResponsiveColumn<EvaluacionProveedor>[] = [
    { key: 'date', header: 'Fecha', render: (item) => fecha(item.evaluationDate) },
    { key: 'quality', header: 'Calidad', className: 'text-right tabular-nums', render: (item) => `${item.qualityScore} / 5` },
    { key: 'delivery', header: 'Entrega', className: 'text-right tabular-nums', render: (item) => `${item.deliveryScore} / 5` },
    { key: 'service', header: 'Servicio', className: 'text-right tabular-nums', render: (item) => `${item.serviceScore} / 5` },
    {
      key: 'average',
      header: 'Promedio',
      className: 'text-right',
      render: (item) => (
        <span className="font-bold tabular-nums text-blue-700 dark:text-blue-300">
          {((item.qualityScore + item.deliveryScore + item.serviceScore) / 3).toFixed(1)}
        </span>
      ),
    },
    {
      key: 'notes',
      header: 'Comentarios',
      hideOnMobile: true,
      render: (item) => (
        <span className="block max-w-[280px] truncate text-xs text-slate-500" title={item.notes || ''}>
          {item.notes || '—'}
        </span>
      ),
    },
    {
      key: 'actions',
      header: '',
      className: 'text-right',
      render: (item) =>
        puedeAprobar ? (
          <AccionesTabla
            acciones={[
              {
                label: 'Editar',
                icon: Pencil,
                tone: 'neutral',
                onClick: () => abrirEdicionEvaluacion(item),
              },
              {
                label: 'Eliminar',
                icon: Trash2,
                tone: 'danger',
                onClick: () => setEvaluacionAEliminar(item),
              },
            ]}
          />
        ) : null,
    },
  ];

  const precioColumns: ResponsiveColumn<PrecioProveedor>[] = [
    {
      key: 'supplier',
      header: 'Proveedor',
      render: (item) => (
        <div>
          <p className="font-semibold">{item.supplier?.businessName || '—'}</p>
          <p className="text-xs text-slate-500">{item.supplier?.taxId || 'Sin RUC'}</p>
        </div>
      ),
    },
    {
      key: 'unitPrice',
      header: 'Precio unitario',
      className: 'text-right',
      render: (item) => <span className="font-bold tabular-nums">{moneda(item.unitPrice)}</span>,
    },
    { key: 'minimum', header: 'Cant. mínima', className: 'text-right tabular-nums', render: (item) => item.minimumQuantity },
    { key: 'lead', header: 'Plazo', className: 'text-right tabular-nums', render: (item) => `${item.leadTimeDays} día(s)` },
    {
      key: 'validity',
      header: 'Vigencia',
      hideOnMobile: true,
      render: (item) => (
        <span className="text-xs">
          {fecha(item.validFrom)} → {item.validUntil ? fecha(item.validUntil) : 'sin límite'}
        </span>
      ),
    },
    {
      key: 'active',
      header: 'Activo',
      render: (item) => (
        <Insignia tone={item.active ? 'emerald' : 'slate'}>{item.active ? 'Activo' : 'Inactivo'}</Insignia>
      ),
    },
    {
      key: 'actions',
      header: '',
      className: 'text-right',
      render: (item) =>
        puedeAprobar ? (
          <AccionesTabla
            acciones={[
              {
                label: 'Eliminar',
                icon: Trash2,
                tone: 'danger',
                onClick: () => setPrecioAEliminar(item),
              },
            ]}
          />
        ) : null,
    },
  ];

  const inspeccionColumns: ResponsiveColumn<InspeccionRecepcion>[] = [
    {
      key: 'product',
      header: 'Producto',
      render: (item) => (
        <div>
          <p className="font-semibold">{item.product?.name || '—'}</p>
          <p className="text-xs text-slate-500">{item.product?.code || ''}</p>
        </div>
      ),
    },
    {
      key: 'result',
      header: 'Resultado',
      render: (item) => (
        <Insignia tone={tonoResultado(item.result)}>{etiquetaResultado(item.result)}</Insignia>
      ),
    },
    { key: 'accepted', header: 'Aceptadas', className: 'text-right tabular-nums', render: (item) => item.acceptedQuantity },
    { key: 'rejected', header: 'Rechazadas', className: 'text-right tabular-nums', render: (item) => item.rejectedQuantity },
    { key: 'inspectedAt', header: 'Fecha', render: (item) => fecha(item.inspectedAt) },
    {
      key: 'observations',
      header: 'Observaciones',
      hideOnMobile: true,
      render: (item) => (
        <span className="block max-w-[240px] truncate text-xs text-slate-500" title={item.observations || ''}>
          {item.observations || '—'}
        </span>
      ),
    },
    {
      key: 'actions',
      header: '',
      className: 'text-right',
      render: (item) =>
        puedeRecepcionar ? (
          <AccionesTabla
            acciones={[
              {
                label: 'Editar',
                icon: Pencil,
                tone: 'neutral',
                onClick: () => abrirEdicionInspeccion(item),
              },
              {
                label: 'Eliminar',
                icon: Trash2,
                tone: 'danger',
                onClick: () => setInspeccionAEliminar(item),
              },
            ]}
          />
        ) : null,
    },
  ];

  const secciones: Array<{
    value: Seccion;
    label: string;
    icon: ComponentType<{ size?: number; className?: string }>;
    count?: number;
  }> = [
    { value: 'incidencias', label: 'Incidencias', icon: TriangleAlert, count: incidencias.length },
    { value: 'evaluaciones', label: 'Evaluaciones', icon: Star, count: evaluaciones.length },
    { value: 'precios', label: 'Precios y ofertas', icon: Tag, count: ofertas.length },
    { value: 'inspecciones', label: 'Inspecciones', icon: ClipboardCheck, count: inspecciones.length },
  ];

  const header = (
    <section className="relative overflow-hidden rounded-2xl border border-slate-200 bg-white p-5 shadow-sm dark:border-slate-700 dark:bg-slate-900">
      <div className="absolute inset-x-0 top-0 h-1 bg-gradient-to-r from-emerald-500 via-teal-500 to-sky-400" />
      <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
        <div className="flex items-start gap-3">
          <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-gradient-to-br from-emerald-600 to-teal-600 text-white shadow-lg shadow-emerald-600/20">
            <ShieldCheck size={22} />
          </div>
          <div>
            <h2 className="text-lg font-bold tracking-tight text-slate-900 dark:text-white">
              Calidad de proveedores
            </h2>
            <p className="mt-1 max-w-2xl text-sm leading-relaxed text-slate-500 dark:text-slate-400">
              Incidencias, evaluaciones, precios e inspecciones de recepción en un solo lugar.
            </p>
          </div>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <span className="rounded-full bg-slate-100 px-2.5 py-1 text-[11px] font-semibold text-slate-500 dark:bg-slate-800 dark:text-slate-300">
            {incidencias.length} incidencia(s) abierta(s)
          </span>
          {puedeVer && (
            <button
              type="button"
              onClick={() => {
                void cargarIncidencias();
                void cargarRecepciones();
              }}
              className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs font-semibold text-slate-600 transition hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-300 dark:hover:bg-slate-800"
            >
              <RefreshCw size={14} /> Actualizar
            </button>
          )}
        </div>
      </div>
    </section>
  );

  if (!puedeVer) {
    return (
      <div className="space-y-5">
        {header}
        <section className="flex flex-col items-center justify-center rounded-2xl border border-dashed border-slate-300 bg-slate-50/60 px-6 py-14 text-center dark:border-slate-700 dark:bg-slate-800/30">
          <span className="flex h-14 w-14 items-center justify-center rounded-full bg-white text-slate-400 shadow-sm dark:bg-slate-900 dark:text-slate-500">
            <Lock size={24} />
          </span>
          <h3 className="mt-4 text-base font-bold text-slate-800 dark:text-slate-100">
            Sin acceso a calidad de proveedores
          </h3>
          <p className="mt-1 max-w-md text-sm leading-relaxed text-slate-500 dark:text-slate-400">
            Tu rol no incluye el permiso <strong>COMPRAS:VER</strong>. Solicita acceso al administrador
            para consultar incidencias, evaluaciones, precios e inspecciones.
          </p>
        </section>
      </div>
    );
  }

  return (
    <div className="space-y-5">
      {header}

      <PestanasModulo
        items={secciones}
        value={seccion}
        onChange={(value) => setSeccion(value as Seccion)}
      />

      {/* ------------------------------ Incidencias ----------------------------- */}
      {seccion === 'incidencias' && (
        <section className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm dark:border-slate-700 dark:bg-slate-900">
          <div className="flex flex-col gap-3 border-b border-slate-200 bg-slate-50/50 p-4 dark:border-slate-700 dark:bg-slate-800/20 lg:flex-row lg:items-center lg:justify-between">
            <div>
              <h3 className="font-semibold text-slate-800 dark:text-slate-100">Incidencias abiertas</h3>
              <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">
                Problemas de calidad, entrega, facturación o documentación reportados a proveedores.
              </p>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              {puedeEditarIncidencias && (
                <button
                  type="button"
                  onClick={abrirIncidencia}
                  disabled={suppliers.length === 0}
                  title={
                    suppliers.length === 0
                      ? 'No hay proveedores cargados (PROVEEDORES:VER)'
                      : undefined
                  }
                  className="inline-flex items-center gap-1.5 rounded-xl bg-blue-600 px-3.5 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-blue-500 disabled:cursor-not-allowed disabled:opacity-50"
                >
                  <Plus size={16} /> Nueva incidencia
                </button>
              )}
            </div>
          </div>
          {!puedeEditarIncidencias && (
            <AvisoLectura permiso="COMPRAS:EDITAR" accion="registrar, resolver o eliminar incidencias" />
          )}
          {!canViewSuppliers && (
            <AvisoDatos
              permiso="PROVEEDORES:VER"
              detalle="no se cargó el listado de proveedores y no podrás registrar incidencias."
            />
          )}
          {cargandoIncidencias ? (
            <Cargando label="Cargando incidencias" />
          ) : (
            <ResponsiveTable
              columns={incidenciaColumns}
              rows={incidencias}
              keyField={(item) => item.id}
              emptyMessage="No hay incidencias abiertas."
              pageSize={8}
              itemLabel="incidencias"
            />
          )}
        </section>
      )}

      {/* ------------------------------ Evaluaciones ---------------------------- */}
      {seccion === 'evaluaciones' && (
        <section className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm dark:border-slate-700 dark:bg-slate-900">
          <div className="flex flex-col gap-3 border-b border-slate-200 bg-slate-50/50 p-4 dark:border-slate-700 dark:bg-slate-800/20 lg:flex-row lg:items-end lg:justify-between">
            <div className="w-full lg:max-w-sm">
              <h3 className="text-sm font-bold text-slate-800 dark:text-slate-100">Evaluaciones</h3>
              <p className="mb-3 mt-0.5 text-xs text-slate-500 dark:text-slate-400">
                Evaluaciones de calidad, entrega y servicio con puntajes de 1 a 5.
              </p>
              <label className="block text-sm">
                <span className="mb-1.5 block font-semibold text-slate-700 dark:text-slate-200">Proveedor</span>
                <select
                  value={evaluacionSupplierId}
                  onChange={(event) => setEvaluacionSupplierId(Number(event.target.value))}
                  disabled={suppliers.length === 0}
                  className={estiloCampo}
                >
                  <option value={0}>Selecciona un proveedor</option>
                  {suppliers.map((supplier) => (
                    <option key={supplier.id} value={supplier.id}>
                      {supplier.businessName}
                    </option>
                  ))}
                </select>
              </label>
            </div>
            {puedeAprobar && (
              <button
                type="button"
                onClick={abrirEvaluacion}
                disabled={suppliers.length === 0}
                title={suppliers.length === 0 ? 'No hay proveedores cargados (PROVEEDORES:VER)' : undefined}
                className="inline-flex items-center gap-1.5 rounded-xl bg-blue-600 px-3.5 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-blue-500 disabled:cursor-not-allowed disabled:opacity-50"
              >
                <Plus size={16} /> Nueva evaluación
              </button>
            )}
          </div>
          {!puedeAprobar && (
            <AvisoLectura permiso="COMPRAS:APROBAR" accion="registrar, editar o eliminar evaluaciones" />
          )}
          {!canViewSuppliers && (
            <AvisoDatos
              permiso="PROVEEDORES:VER"
              detalle="no se cargó el listado de proveedores para evaluar."
            />
          )}
          {cargandoEvaluaciones ? (
            <Cargando label="Cargando evaluaciones" />
          ) : (
            <ResponsiveTable
              columns={evaluacionColumns}
              rows={evaluaciones}
              keyField={(item) => item.id}
              emptyMessage={
                evaluacionSupplierId
                  ? 'Este proveedor aún no tiene evaluaciones.'
                  : 'Selecciona un proveedor para ver sus evaluaciones.'
              }
              pageSize={8}
              itemLabel="evaluaciones"
            />
          )}
        </section>
      )}

      {/* --------------------------- Precios y ofertas -------------------------- */}
      {seccion === 'precios' && (
        <section className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm dark:border-slate-700 dark:bg-slate-900">
          <div className="flex flex-col gap-3 border-b border-slate-200 bg-slate-50/50 p-4 dark:border-slate-700 dark:bg-slate-800/20 lg:flex-row lg:items-end lg:justify-between">
            <div className="grid w-full gap-3 sm:grid-cols-2 lg:max-w-2xl">
              <div className="sm:col-span-2">
                <h3 className="text-sm font-bold text-slate-800 dark:text-slate-100">Precios y ofertas</h3>
                <p className="mt-0.5 text-xs text-slate-500 dark:text-slate-400">
                  Compara precios unitarios vigentes por proveedor y producto.
                </p>
              </div>
              <label className="block text-sm">
                <span className="mb-1.5 block font-semibold text-slate-700 dark:text-slate-200">Proveedor</span>
                <select
                  value={precioSupplierId}
                  onChange={(event) => setPrecioSupplierId(Number(event.target.value))}
                  disabled={suppliers.length === 0}
                  className={estiloCampo}
                >
                  <option value={0}>Selecciona un proveedor</option>
                  {suppliers.map((supplier) => (
                    <option key={supplier.id} value={supplier.id}>
                      {supplier.businessName}
                    </option>
                  ))}
                </select>
              </label>
              <label className="block text-sm">
                <span className="mb-1.5 block font-semibold text-slate-700 dark:text-slate-200">Producto</span>
                <select
                  value={precioProductId}
                  onChange={(event) => setPrecioProductId(Number(event.target.value))}
                  disabled={products.length === 0}
                  className={estiloCampo}
                >
                  <option value={0}>Selecciona un producto</option>
                  {products.map((product) => (
                    <option key={product.id} value={product.id}>
                      {product.name} · {product.code}
                    </option>
                  ))}
                </select>
              </label>
            </div>
            {puedeAprobar && (
              <button
                type="button"
                onClick={abrirPrecio}
                disabled={suppliers.length === 0 || products.length === 0}
                title={
                  suppliers.length === 0 || products.length === 0
                    ? 'Faltan proveedores o productos cargados'
                    : undefined
                }
                className="inline-flex items-center gap-1.5 rounded-xl bg-blue-600 px-3.5 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-blue-500 disabled:cursor-not-allowed disabled:opacity-50"
              >
                <Plus size={16} /> Registrar precio
              </button>
            )}
          </div>
          {!puedeAprobar && (
            <AvisoLectura permiso="COMPRAS:APROBAR" accion="registrar, actualizar o dar de baja precios" />
          )}
          {!canViewProducts && (
            <AvisoDatos
              permiso="PRODUCTOS:VER"
              detalle="no se cargó el catálogo y no puedes consultar ni registrar ofertas."
            />
          )}
          {!canViewSuppliers && (
            <AvisoDatos
              permiso="PROVEEDORES:VER"
              detalle="no se cargó el listado de proveedores para registrar precios."
            />
          )}
          {cargandoOfertas ? (
            <Cargando label="Cargando ofertas" />
          ) : (
            <ResponsiveTable
              columns={precioColumns}
              rows={ofertas}
              keyField={(item) => item.id}
              emptyMessage={
                precioProductId
                  ? 'No hay ofertas activas para este producto.'
                  : 'Selecciona un producto para comparar ofertas.'
              }
              pageSize={8}
              itemLabel="ofertas"
            />
          )}
        </section>
      )}

      {/* ------------------------------ Inspecciones ---------------------------- */}
      {seccion === 'inspecciones' && (
        <div className="space-y-4">
          <section className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm dark:border-slate-700 dark:bg-slate-900">
            <div className="flex flex-col gap-3 border-b border-slate-200 bg-slate-50/50 p-4 dark:border-slate-700 dark:bg-slate-800/20 lg:flex-row lg:items-end lg:justify-between">
              <div className="w-full lg:max-w-lg">
                <h3 className="text-sm font-bold text-slate-800 dark:text-slate-100">Inspecciones</h3>
                <p className="mb-3 mt-0.5 text-xs text-slate-500 dark:text-slate-400">
                  Registra el resultado de la revisión de productos recibidos.
                </p>
                <label className="block text-sm">
                  <span className="mb-1.5 block font-semibold text-slate-700 dark:text-slate-200">
                    Recepción de compra
                  </span>
                  <select
                    value={recepcionId}
                    onChange={(event) => setRecepcionId(Number(event.target.value))}
                    disabled={recepciones.length === 0}
                    className={estiloCampo}
                  >
                    <option value={0}>Selecciona una recepción</option>
                    {recepciones.map((recepcion) => (
                      <option key={recepcion.id} value={recepcion.id}>
                        {recepcion.receiptNumber} · {recepcion.orderCode} · {fecha(recepcion.receivedAt)}
                      </option>
                    ))}
                  </select>
                </label>
                <p className="mt-2 text-xs text-slate-500 dark:text-slate-400">
                  {cargandoRecepciones
                    ? 'Cargando recepciones…'
                    : recepciones.length === 0
                      ? 'No hay recepciones de compra registradas en órdenes recibidas o parciales.'
                      : `${recepciones.length} recepción(es) disponibles.`}
                </p>
              </div>
              <span className="inline-flex items-center gap-1.5 self-start rounded-full bg-slate-100 px-2.5 py-1 text-[11px] font-semibold text-slate-500 dark:bg-slate-800 dark:text-slate-300">
                <Truck size={13} /> Recepciones de compra
              </span>
            </div>
            {!puedeRecepcionar && (
              <AvisoLectura permiso="COMPRAS:RECEPCIONAR" accion="registrar, editar o eliminar inspecciones de recepción" />
            )}
            {cargandoRecepciones || cargandoInspecciones ? (
              <Cargando label="Cargando inspecciones" />
            ) : (
              <ResponsiveTable
                columns={inspeccionColumns}
                rows={inspecciones}
                keyField={(item) => item.id}
                emptyMessage={
                  recepcionId
                    ? 'Esta recepción aún no tiene inspecciones registradas.'
                    : 'Selecciona una recepción para ver sus inspecciones.'
                }
                pageSize={8}
                itemLabel="inspecciones"
              />
            )}
          </section>

          {puedeRecepcionar && (
            <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm dark:border-slate-700 dark:bg-slate-900">
              <div className="mb-4 flex items-start gap-3">
                <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-emerald-50 text-emerald-600 dark:bg-emerald-500/15 dark:text-emerald-300">
                  <PackageCheck size={18} />
                </div>
                <div>
                  <h3 className="font-semibold text-slate-800 dark:text-slate-100">Registrar inspección</h3>
                  <p className="mt-0.5 text-sm text-slate-500 dark:text-slate-400">
                    Verifica las cantidades aceptadas y rechazadas de un producto recibido.
                  </p>
                </div>
              </div>

              {productosRecepcion.length === 0 ? (
                <div className="flex flex-col items-center justify-center rounded-xl border border-dashed border-slate-200 bg-slate-50/50 px-4 py-8 text-center dark:border-slate-700 dark:bg-slate-800/20">
                  <span className="mb-2 flex h-10 w-10 items-center justify-center rounded-full bg-white text-slate-400 shadow-sm dark:bg-slate-900 dark:text-slate-500">
                    <PackageCheck size={18} />
                  </span>
                  <p className="text-sm font-semibold text-slate-600 dark:text-slate-300">Sin productos para inspeccionar</p>
                  <p className="mt-1 text-xs text-slate-400 dark:text-slate-500">
                    Selecciona una recepción con productos para registrar una inspección.
                  </p>
                </div>
              ) : (
                <div className="space-y-4">
                  <SeccionFormulario
                    title="Datos de la inspección"
                    description="El producto debe pertenecer a la recepción seleccionada."
                    icon={ClipboardCheck}
                    contentClassName="sm:grid-cols-2 lg:grid-cols-4"
                  >
                    <CampoFormulario label="Producto" required className="sm:col-span-2">
                      <select
                        value={inspeccionForm.productId}
                        onChange={(event) =>
                          setInspeccionForm({ ...inspeccionForm, productId: Number(event.target.value) })
                        }
                        className={estiloCampo}
                      >
                        {productosRecepcion.map((item) => (
                          <option key={item.product.id} value={item.product.id}>
                            {item.product.name} · recibido {item.quantity}
                          </option>
                        ))}
                      </select>
                    </CampoFormulario>
                    <CampoFormulario label="Resultado" required>
                      <select
                        value={inspeccionForm.result}
                        onChange={(event) =>
                          setInspeccionForm({
                            ...inspeccionForm,
                            result: event.target.value as ResultadoInspeccion,
                          })
                        }
                        className={estiloCampo}
                      >
                        {RESULTADOS.map((item) => (
                          <option key={item.value} value={item.value}>
                            {item.label}
                          </option>
                        ))}
                      </select>
                    </CampoFormulario>
                    <CampoFormulario
                      label="Cantidad recibida"
                      hint="Según la recepción seleccionada."
                    >
                      <input
                        value={
                          productosRecepcion.find((item) => item.product.id === inspeccionForm.productId)
                            ?.quantity ?? 0
                        }
                        readOnly
                        className={cn(estiloCampo, 'bg-slate-50')}
                      />
                    </CampoFormulario>
                    <CampoFormulario label="Aceptadas" required>
                      <input
                        type="number"
                        min={0}
                        value={inspeccionForm.acceptedQuantity}
                        onChange={(event) =>
                          setInspeccionForm({
                            ...inspeccionForm,
                            acceptedQuantity: Number(event.target.value),
                          })
                        }
                        className={estiloCampo}
                      />
                    </CampoFormulario>
                    <CampoFormulario label="Rechazadas" required>
                      <input
                        type="number"
                        min={0}
                        value={inspeccionForm.rejectedQuantity}
                        onChange={(event) =>
                          setInspeccionForm({
                            ...inspeccionForm,
                            rejectedQuantity: Number(event.target.value),
                          })
                        }
                        className={estiloCampo}
                      />
                    </CampoFormulario>
                    <CampoFormulario label="Observaciones" className="sm:col-span-2 lg:col-span-4">
                      <textarea
                        rows={3}
                        maxLength={500}
                        value={inspeccionForm.observations}
                        onChange={(event) =>
                          setInspeccionForm({ ...inspeccionForm, observations: event.target.value })
                        }
                        placeholder="Detalle de daños, faltantes o condiciones del producto..."
                        className={estiloCampo}
                      />
                    </CampoFormulario>
                  </SeccionFormulario>

                  <div className="flex flex-wrap items-center justify-between gap-3">
                    <CajaResumen
                      label="Total inspeccionado"
                      value={
                        Number(inspeccionForm.acceptedQuantity || 0) +
                        Number(inspeccionForm.rejectedQuantity || 0)
                      }
                      helper="Suma de aceptadas y rechazadas."
                    />
                    <button
                      type="button"
                      onClick={guardarInspeccion}
                      disabled={guardando || !recepcionId}
                      className="inline-flex items-center gap-2 rounded-xl bg-emerald-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-emerald-500 disabled:cursor-not-allowed disabled:opacity-50"
                    >
                      <Check size={16} /> {guardando ? 'Guardando...' : 'Registrar inspección'}
                    </button>
                  </div>
                </div>
              )}
            </section>
          )}
        </div>
      )}

      {/* -------------------------------- modales ------------------------------- */}
      {incidenciaOpen && (
        <Modal
          title="Nueva incidencia de proveedor"
          description="Registra un problema para su seguimiento hasta la resolución."
          icon={TriangleAlert}
          onClose={() => setIncidenciaOpen(false)}
          footer={
            <>
              <button
                type="button"
                onClick={() => setIncidenciaOpen(false)}
                className="rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-semibold text-slate-600 dark:border-slate-600 dark:text-slate-300"
              >
                Cancelar
              </button>
              <button
                type="button"
                onClick={guardarIncidencia}
                disabled={guardando}
                className="rounded-xl bg-blue-600 px-5 py-2.5 text-sm font-semibold text-white disabled:opacity-50"
              >
                {guardando ? 'Guardando...' : 'Registrar incidencia'}
              </button>
            </>
          }
        >
          <div className="space-y-4">
            <AvisoFormulario>
              La incidencia quedará abierta y disponible para su resolución desde esta pestaña.
            </AvisoFormulario>
            <SeccionFormulario
              title="Datos de la incidencia"
              description="Identifica al proveedor y el tipo de problema."
              icon={ShieldCheck}
              contentClassName="sm:grid-cols-2"
            >
              <CampoFormulario label="Proveedor" required className="sm:col-span-2">
                <select
                  value={incidenciaForm.supplierId}
                  onChange={(event) =>
                    setIncidenciaForm({ ...incidenciaForm, supplierId: Number(event.target.value) })
                  }
                  className={estiloCampo}
                >
                  <option value={0}>Selecciona un proveedor</option>
                  {suppliers.map((supplier) => (
                    <option key={supplier.id} value={supplier.id}>
                      {supplier.businessName}
                    </option>
                  ))}
                </select>
              </CampoFormulario>
              <CampoFormulario label="Tipo" required>
                <select
                  value={incidenciaForm.category}
                  onChange={(event) =>
                    setIncidenciaForm({
                      ...incidenciaForm,
                      category: event.target.value as IncidenciaCategoria,
                    })
                  }
                  className={estiloCampo}
                >
                  {CATEGORIAS.map((item) => (
                    <option key={item.value} value={item.value}>
                      {item.label}
                    </option>
                  ))}
                </select>
              </CampoFormulario>
              <CampoFormulario label="Severidad" required>
                <select
                  value={incidenciaForm.priority}
                  onChange={(event) =>
                    setIncidenciaForm({
                      ...incidenciaForm,
                      priority: event.target.value as IncidenciaPrioridad,
                    })
                  }
                  className={estiloCampo}
                >
                  {PRIORIDADES.map((item) => (
                    <option key={item.value} value={item.value}>
                      {item.label}
                    </option>
                  ))}
                </select>
              </CampoFormulario>
              <CampoFormulario
                label="Descripción"
                required
                className="sm:col-span-2"
                hint="Máximo 500 caracteres."
              >
                <textarea
                  rows={4}
                  maxLength={500}
                  value={incidenciaForm.description}
                  onChange={(event) =>
                    setIncidenciaForm({ ...incidenciaForm, description: event.target.value })
                  }
                  placeholder="Describe el problema, las unidades afectadas y el impacto..."
                  className={estiloCampo}
                />
              </CampoFormulario>
            </SeccionFormulario>
          </div>
        </Modal>
      )}

      {evaluacionOpen && (
        <Modal
          title={evaluacionEdicion ? 'Editar evaluación de proveedor' : 'Nueva evaluación de proveedor'}
          description="Puntúa calidad, entrega y servicio de 1 a 5."
          icon={Star}
          onClose={cerrarEvaluacion}
          footer={
            <>
              <button
                type="button"
                onClick={cerrarEvaluacion}
                className="rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-semibold text-slate-600 dark:border-slate-600 dark:text-slate-300"
              >
                Cancelar
              </button>
              <button
                type="button"
                onClick={guardarEvaluacion}
                disabled={guardando}
                className="rounded-xl bg-blue-600 px-5 py-2.5 text-sm font-semibold text-white disabled:opacity-50"
              >
                {guardando
                  ? 'Guardando...'
                  : evaluacionEdicion
                    ? 'Guardar cambios'
                    : 'Registrar evaluación'}
              </button>
            </>
          }
        >
          <div className="space-y-4">
            <AvisoFormulario>
              {evaluacionEdicion
                ? 'Actualiza los puntajes y comentarios de esta evaluación; el proveedor no cambia.'
                : 'La evaluación se asocia al proveedor seleccionado y alimenta su promedio de calidad.'}
            </AvisoFormulario>
            <SeccionFormulario
              title="Datos de la evaluación"
              description="Selecciona la fecha y los puntajes."
              icon={Star}
              contentClassName="sm:grid-cols-2"
            >
              <CampoFormulario label="Proveedor" required>
                <select
                  value={evaluacionEdicion?.supplier?.id ?? evaluacionSupplierId}
                  onChange={(event) => setEvaluacionSupplierId(Number(event.target.value))}
                  disabled={Boolean(evaluacionEdicion)}
                  className={estiloCampo}
                >
                  <option value={0}>Selecciona un proveedor</option>
                  {suppliers.map((supplier) => (
                    <option key={supplier.id} value={supplier.id}>
                      {supplier.businessName}
                    </option>
                  ))}
                </select>
              </CampoFormulario>
              <CampoFormulario label="Fecha de evaluación" required>
                <SelectorFecha
                  value={evaluacionForm.evaluationDate}
                  onChange={(value) => setEvaluacionForm({ ...evaluacionForm, evaluationDate: value })}
                />
              </CampoFormulario>
              {(
                [
                  ['qualityScore', 'Calidad'],
                  ['deliveryScore', 'Entrega'],
                  ['serviceScore', 'Servicio'],
                ] as Array<['qualityScore' | 'deliveryScore' | 'serviceScore', string]>
              ).map(([key, label]) => (
                <CampoFormulario key={key} label={label} required hint="1 = muy malo · 5 = excelente.">
                  <select
                    value={evaluacionForm[key]}
                    onChange={(event) =>
                      setEvaluacionForm({ ...evaluacionForm, [key]: Number(event.target.value) })
                    }
                    className={estiloCampo}
                  >
                    {[1, 2, 3, 4, 5].map((score) => (
                      <option key={score} value={score}>
                        {score}
                      </option>
                    ))}
                  </select>
                </CampoFormulario>
              ))}
              <CampoFormulario label="Comentarios" className="sm:col-span-2">
                <textarea
                  rows={3}
                  maxLength={500}
                  value={evaluacionForm.notes}
                  onChange={(event) => setEvaluacionForm({ ...evaluacionForm, notes: event.target.value })}
                  placeholder="Observaciones sobre el desempeño del proveedor..."
                  className={estiloCampo}
                />
              </CampoFormulario>
            </SeccionFormulario>
            <CajaResumen
              label="Promedio"
              value={(
                (evaluacionForm.qualityScore + evaluacionForm.deliveryScore + evaluacionForm.serviceScore) / 3
              ).toFixed(1)}
              helper="Promedio simple de los tres puntajes."
            />
          </div>
        </Modal>
      )}

      {precioOpen && (
        <Modal
          title="Registrar precio de proveedor"
          description="Define el precio y las condiciones de la oferta."
          icon={Tag}
          onClose={() => setPrecioOpen(false)}
          footer={
            <>
              <button
                type="button"
                onClick={() => setPrecioOpen(false)}
                className="rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-semibold text-slate-600 dark:border-slate-600 dark:text-slate-300"
              >
                Cancelar
              </button>
              <button
                type="button"
                onClick={guardarPrecioForm}
                disabled={guardando}
                className="rounded-xl bg-blue-600 px-5 py-2.5 text-sm font-semibold text-white disabled:opacity-50"
              >
                {guardando ? 'Guardando...' : 'Registrar precio'}
              </button>
            </>
          }
        >
          <div className="space-y-4">
            <AvisoFormulario>
              Si ya existe un precio para el proveedor y producto, se actualizarán sus condiciones.
            </AvisoFormulario>
            <SeccionFormulario
              title="Oferta"
              description="Proveedor, producto y condiciones comerciales."
              icon={Tag}
              contentClassName="sm:grid-cols-2"
            >
              <CampoFormulario label="Proveedor" required>
                <select
                  value={precioForm.supplierId}
                  onChange={(event) =>
                    setPrecioForm({ ...precioForm, supplierId: Number(event.target.value) })
                  }
                  className={estiloCampo}
                >
                  <option value={0}>Selecciona un proveedor</option>
                  {suppliers.map((supplier) => (
                    <option key={supplier.id} value={supplier.id}>
                      {supplier.businessName}
                    </option>
                  ))}
                </select>
              </CampoFormulario>
              <CampoFormulario label="Producto" required>
                <select
                  value={precioForm.productId}
                  onChange={(event) => {
                    const productId = Number(event.target.value);
                    const producto = products.find((item) => item.id === productId);
                    setPrecioForm({
                      ...precioForm,
                      productId,
                      unitPrice: producto?.purchasePrice ?? precioForm.unitPrice,
                    });
                  }}
                  className={estiloCampo}
                >
                  <option value={0}>Selecciona un producto</option>
                  {products.map((product) => (
                    <option key={product.id} value={product.id}>
                      {product.name} · {product.code}
                    </option>
                  ))}
                </select>
              </CampoFormulario>
              <CampoFormulario label="Precio unitario (S/)" required>
                <input
                  type="number"
                  min={0}
                  step={0.01}
                  value={precioForm.unitPrice}
                  onChange={(event) =>
                    setPrecioForm({ ...precioForm, unitPrice: Number(event.target.value) })
                  }
                  className={estiloCampo}
                />
              </CampoFormulario>
              <CampoFormulario label="Cantidad mínima" required>
                <input
                  type="number"
                  min={1}
                  value={precioForm.minimumQuantity}
                  onChange={(event) =>
                    setPrecioForm({ ...precioForm, minimumQuantity: Number(event.target.value) })
                  }
                  className={estiloCampo}
                />
              </CampoFormulario>
              <CampoFormulario label="Plazo de entrega (días)" required>
                <input
                  type="number"
                  min={0}
                  value={precioForm.leadTimeDays}
                  onChange={(event) =>
                    setPrecioForm({ ...precioForm, leadTimeDays: Number(event.target.value) })
                  }
                  className={estiloCampo}
                />
              </CampoFormulario>
              <CampoFormulario label="Vigencia desde" required>
                <SelectorFecha
                  value={precioForm.validFrom}
                  onChange={(value) => setPrecioForm({ ...precioForm, validFrom: value })}
                />
              </CampoFormulario>
              <CampoFormulario label="Vigencia hasta" hint="Opcional. Déjalo vacío para sin límite.">
                <SelectorFecha
                  value={precioForm.validUntil}
                  min={precioForm.validFrom}
                  onChange={(value) => setPrecioForm({ ...precioForm, validUntil: value })}
                />
              </CampoFormulario>
              <label className="flex items-center gap-2 self-end pb-2 text-sm font-medium text-slate-700 dark:text-slate-200">
                <input
                  type="checkbox"
                  checked={precioForm.active}
                  onChange={(event) => setPrecioForm({ ...precioForm, active: event.target.checked })}
                  className="h-4 w-4 rounded border-slate-300 text-blue-600 focus:ring-blue-500"
                />
                Oferta activa
              </label>
            </SeccionFormulario>
          </div>
        </Modal>
      )}

      {inspeccionEdicion && (
        <Modal
          title="Editar inspección de recepción"
          description="Ajusta el resultado y las cantidades del control de calidad."
          icon={ClipboardCheck}
          onClose={cerrarEdicionInspeccion}
          footer={
            <>
              <button
                type="button"
                onClick={cerrarEdicionInspeccion}
                className="rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-semibold text-slate-600 dark:border-slate-600 dark:text-slate-300"
              >
                Cancelar
              </button>
              <button
                type="button"
                onClick={guardarEdicionInspeccion}
                disabled={guardando}
                className="rounded-xl bg-blue-600 px-5 py-2.5 text-sm font-semibold text-white disabled:opacity-50"
              >
                {guardando ? 'Guardando...' : 'Guardar cambios'}
              </button>
            </>
          }
        >
          <div className="space-y-4">
            <AvisoFormulario>
              Editar o eliminar una inspección no modifica el stock: es un registro de control de
              calidad.
            </AvisoFormulario>
            <SeccionFormulario
              title="Datos de la inspección"
              description="El producto y la recepción no cambian."
              icon={ClipboardCheck}
              contentClassName="sm:grid-cols-2"
            >
              <CampoFormulario label="Producto" className="sm:col-span-2">
                <input
                  value={
                    inspeccionEdicion.product
                      ? `${inspeccionEdicion.product.name} · ${inspeccionEdicion.product.code}`
                      : '—'
                  }
                  readOnly
                  className={cn(estiloCampo, 'bg-slate-50')}
                />
              </CampoFormulario>
              <CampoFormulario label="Resultado" required>
                <select
                  value={inspeccionEditForm.result}
                  onChange={(event) =>
                    setInspeccionEditForm({
                      ...inspeccionEditForm,
                      result: event.target.value as ResultadoInspeccion,
                    })
                  }
                  className={estiloCampo}
                >
                  {RESULTADOS.map((item) => (
                    <option key={item.value} value={item.value}>
                      {item.label}
                    </option>
                  ))}
                </select>
              </CampoFormulario>
              <CampoFormulario label="Cantidad recibida" hint="Según la recepción seleccionada.">
                <input
                  value={
                    productosRecepcion.find(
                      (item) => item.product.id === inspeccionEdicion.product?.id,
                    )?.quantity ?? 0
                  }
                  readOnly
                  className={cn(estiloCampo, 'bg-slate-50')}
                />
              </CampoFormulario>
              <CampoFormulario label="Aceptadas" required>
                <input
                  type="number"
                  min={0}
                  value={inspeccionEditForm.acceptedQuantity}
                  onChange={(event) =>
                    setInspeccionEditForm({
                      ...inspeccionEditForm,
                      acceptedQuantity: Number(event.target.value),
                    })
                  }
                  className={estiloCampo}
                />
              </CampoFormulario>
              <CampoFormulario label="Rechazadas" required>
                <input
                  type="number"
                  min={0}
                  value={inspeccionEditForm.rejectedQuantity}
                  onChange={(event) =>
                    setInspeccionEditForm({
                      ...inspeccionEditForm,
                      rejectedQuantity: Number(event.target.value),
                    })
                  }
                  className={estiloCampo}
                />
              </CampoFormulario>
              <CampoFormulario label="Observaciones" className="sm:col-span-2">
                <textarea
                  rows={3}
                  maxLength={500}
                  value={inspeccionEditForm.observations}
                  onChange={(event) =>
                    setInspeccionEditForm({
                      ...inspeccionEditForm,
                      observations: event.target.value,
                    })
                  }
                  placeholder="Detalle de daños, faltantes o condiciones del producto..."
                  className={estiloCampo}
                />
              </CampoFormulario>
            </SeccionFormulario>
            <CajaResumen
              label="Total inspeccionado"
              value={
                Number(inspeccionEditForm.acceptedQuantity || 0) +
                Number(inspeccionEditForm.rejectedQuantity || 0)
              }
              helper="Suma de aceptadas y rechazadas."
            />
          </div>
        </Modal>
      )}

      <ConfirmDialog
        open={Boolean(incidenciaAResolver)}
        title="Resolver incidencia"
        message={
          incidenciaAResolver ? (
            <div className="space-y-3 text-left">
              <p>
                <strong>{incidenciaAResolver.supplier?.businessName || 'Proveedor'}</strong>
                {' · '}
                {etiquetaCategoria(incidenciaAResolver.category)}
              </p>
              <p className="line-clamp-2 text-xs text-slate-500 dark:text-slate-400">
                {incidenciaAResolver.description}
              </p>
              <textarea
                rows={3}
                maxLength={500}
                value={resolucion}
                onChange={(event) => setResolucion(event.target.value)}
                placeholder="Describe la solución aplicada..."
                className={estiloCampo}
              />
            </div>
          ) : undefined
        }
        confirmLabel="Resolver"
        busyLabel="Resolviendo..."
        danger={false}
        busy={guardando}
        onCancel={cerrarResolucion}
        onConfirm={confirmarResolucion}
      />

      <ConfirmDialog
        open={Boolean(incidenciaAEliminar)}
        title="Eliminar incidencia"
        message={
          incidenciaAEliminar ? (
            <div className="space-y-2 text-left">
              <p>
                <strong>{incidenciaAEliminar.supplier?.businessName || 'Proveedor'}</strong>
                {' · '}
                {etiquetaCategoria(incidenciaAEliminar.category)}
              </p>
              <p className="line-clamp-2 text-xs">{incidenciaAEliminar.description}</p>
              <p className="text-xs">Esta acción no se puede deshacer.</p>
            </div>
          ) : undefined
        }
        confirmLabel="Eliminar"
        busyLabel="Eliminando..."
        busy={guardando}
        onCancel={() => setIncidenciaAEliminar(null)}
        onConfirm={confirmarEliminarIncidencia}
      />

      <ConfirmDialog
        open={Boolean(evaluacionAEliminar)}
        title="Eliminar evaluación"
        message={
          evaluacionAEliminar ? (
            <div className="space-y-2 text-left">
              <p>
                Evaluación del <strong>{fecha(evaluacionAEliminar.evaluationDate)}</strong>
              </p>
              <p className="text-xs">
                Promedio{' '}
                {(
                  (evaluacionAEliminar.qualityScore +
                    evaluacionAEliminar.deliveryScore +
                    evaluacionAEliminar.serviceScore) /
                  3
                ).toFixed(1)}
                . Esta acción no se puede deshacer.
              </p>
            </div>
          ) : undefined
        }
        confirmLabel="Eliminar"
        busyLabel="Eliminando..."
        busy={guardando}
        onCancel={() => setEvaluacionAEliminar(null)}
        onConfirm={confirmarEliminarEvaluacion}
      />

      <ConfirmDialog
        open={Boolean(precioAEliminar)}
        title="Dar de baja el precio"
        message={
          precioAEliminar ? (
            <div className="space-y-2 text-left">
              <p>
                <strong>{precioAEliminar.supplier?.businessName || 'Proveedor'}</strong>
                {' · '}
                {precioAEliminar.product?.name || 'Producto'}
              </p>
              <p className="text-xs">
                {moneda(precioAEliminar.unitPrice)}. La oferta quedará inactiva y dejará de
                mostrarse entre las vigentes.
              </p>
            </div>
          ) : undefined
        }
        confirmLabel="Dar de baja"
        busyLabel="Procesando..."
        busy={guardando}
        onCancel={() => setPrecioAEliminar(null)}
        onConfirm={confirmarEliminarPrecio}
      />

      <ConfirmDialog
        open={Boolean(inspeccionAEliminar)}
        title="Eliminar inspección"
        message={
          inspeccionAEliminar ? (
            <div className="space-y-2 text-left">
              <p>
                <strong>{inspeccionAEliminar.product?.name || 'Producto'}</strong>
                {' · '}
                {etiquetaResultado(inspeccionAEliminar.result)}
              </p>
              <p className="text-xs">
                Aceptadas {inspeccionAEliminar.acceptedQuantity} · rechazadas{' '}
                {inspeccionAEliminar.rejectedQuantity}. No se modifica el stock.
              </p>
            </div>
          ) : undefined
        }
        confirmLabel="Eliminar"
        busyLabel="Eliminando..."
        busy={guardando}
        onCancel={() => setInspeccionAEliminar(null)}
        onConfirm={confirmarEliminarInspeccion}
      />
    </div>
  );
}
