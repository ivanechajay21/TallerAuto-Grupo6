import api from './api';
import { getPurchases, getReceptions } from './comprasServicio';

/**
 * Servicios del módulo de calidad de proveedores.
 *
 * Agrupa incidencias, evaluaciones, precios/ofertas e inspecciones de recepción.
 * Se mantiene separado de `comprasServicio` para no interferir con los flujos de
 * órdenes, reposición y cuentas por pagar.
 */

export interface ProveedorCalidad {
  id: number;
  businessName: string;
  taxId?: string;
  contactName?: string | null;
  email?: string | null;
  phone?: string | null;
  active?: boolean;
}

export interface ProductoCalidad {
  id: number;
  code: string;
  name: string;
  currentStock?: number;
  purchasePrice?: number;
}

export interface OrdenCompraResumen {
  id: number;
  code: string;
  status?: string;
}

/* ------------------------------------------------------------------------- */
/* Incidencias de proveedor                                                   */
/* ------------------------------------------------------------------------- */

export type IncidenciaCategoria = 'CALIDAD' | 'ENTREGA' | 'FACTURACION' | 'DOCUMENTACION';
export type IncidenciaPrioridad = 'BAJA' | 'MEDIA' | 'ALTA' | 'CRITICA';

export interface IncidenciaProveedor {
  id: number;
  supplier: ProveedorCalidad | null;
  purchaseOrder?: OrdenCompraResumen | null;
  category: string;
  priority: string;
  status: string;
  description: string;
  reportedAt: string;
  resolvedAt?: string | null;
  resolution?: string | null;
}

export interface NuevaIncidencia {
  category: IncidenciaCategoria;
  priority: IncidenciaPrioridad;
  description: string;
}

/** Lista las incidencias abiertas. Requiere COMPRAS:VER. */
export const listarIncidencias = () =>
  api.get<IncidenciaProveedor[]>('/incidencias-proveedor').then((response) => response.data);

/** Registra una incidencia para un proveedor. Requiere COMPRAS:EDITAR. */
export const crearIncidencia = (supplierId: number, payload: NuevaIncidencia, orderId?: number) =>
  api
    .post<IncidenciaProveedor>(`/incidencias-proveedor/proveedor/${supplierId}`, payload, {
      params: orderId ? { orderId } : undefined,
    })
    .then((response) => response.data);

/** Marca una incidencia como resuelta. Requiere COMPRAS:EDITAR. */
export const resolverIncidencia = (id: number, resolution: string) =>
  api
    .patch<IncidenciaProveedor>(`/incidencias-proveedor/${id}/resolver`, null, {
      params: { resolution },
    })
    .then((response) => response.data);

/** Elimina definitivamente una incidencia. Requiere COMPRAS:EDITAR. */
export const deleteIncident = (id: number) =>
  api.delete<void>(`/incidencias-proveedor/${id}`).then(() => undefined);

/* ------------------------------------------------------------------------- */
/* Evaluaciones de proveedor                                                  */
/* ------------------------------------------------------------------------- */

export interface EvaluacionProveedor {
  id: number;
  supplier: ProveedorCalidad | null;
  evaluationDate: string;
  qualityScore: number;
  deliveryScore: number;
  serviceScore: number;
  notes?: string | null;
  createdAt?: string;
}

export interface NuevaEvaluacion {
  evaluationDate: string;
  qualityScore: number;
  deliveryScore: number;
  serviceScore: number;
  notes?: string;
}

/** Evaluaciones registradas para un proveedor. Requiere COMPRAS:VER. */
export const listarEvaluaciones = (supplierId: number) =>
  api
    .get<EvaluacionProveedor[]>(`/abastecimiento/proveedores/${supplierId}/evaluaciones`)
    .then((response) => response.data);

/** Registra una evaluación con puntajes de 1 a 5. Requiere COMPRAS:APROBAR. */
export const crearEvaluacion = (supplierId: number, payload: NuevaEvaluacion) =>
  api
    .post<EvaluacionProveedor>(`/abastecimiento/proveedores/${supplierId}/evaluaciones`, payload)
    .then((response) => response.data);

/** Actualiza una evaluación existente del proveedor. Requiere COMPRAS:APROBAR. */
export const updateEvaluation = (
  supplierId: number,
  id: number,
  payload: NuevaEvaluacion,
) =>
  api
    .put<EvaluacionProveedor>(
      `/abastecimiento/proveedores/${supplierId}/evaluaciones/${id}`,
      payload,
    )
    .then((response) => response.data);

/** Elimina definitivamente una evaluación. Requiere COMPRAS:APROBAR. */
export const deleteEvaluation = (supplierId: number, id: number) =>
  api
    .delete<void>(`/abastecimiento/proveedores/${supplierId}/evaluaciones/${id}`)
    .then(() => undefined);

/* ------------------------------------------------------------------------- */
/* Precios y ofertas                                                          */
/* ------------------------------------------------------------------------- */

export interface PrecioProveedor {
  id: number;
  supplier: ProveedorCalidad | null;
  product: ProductoCalidad | null;
  unitPrice: number;
  minimumQuantity: number;
  leadTimeDays: number;
  validFrom: string;
  validUntil?: string | null;
  active: boolean;
}

export interface PrecioProveedorPayload {
  unitPrice: number;
  minimumQuantity: number;
  leadTimeDays: number;
  validFrom: string;
  validUntil?: string | null;
  active?: boolean;
}

/** Ofertas activas de un producto, ordenadas por precio. Requiere COMPRAS:VER. */
export const listarOfertas = (productId: number) =>
  api
    .get<PrecioProveedor[]>(`/abastecimiento/productos/${productId}/ofertas`)
    .then((response) => response.data);

/** Crea o actualiza el precio de un proveedor para un producto. Requiere COMPRAS:APROBAR. */
export const guardarPrecio = (supplierId: number, productId: number, payload: PrecioProveedorPayload) =>
  api
    .put<PrecioProveedor>(
      `/abastecimiento/proveedores/${supplierId}/productos/${productId}/precio`,
      payload,
    )
    .then((response) => response.data);

/** Da de baja lógica el precio de un proveedor para un producto. Requiere COMPRAS:APROBAR. */
export const deletePrice = (supplierId: number, productId: number) =>
  api
    .delete<void>(`/abastecimiento/proveedores/${supplierId}/productos/${productId}/precio`)
    .then(() => undefined);

/* ------------------------------------------------------------------------- */
/* Inspecciones de recepción de compra                                        */
/* ------------------------------------------------------------------------- */

/** Resultados admitidos por el backend (`InspeccionRecepcionCompraService`). */
export type ResultadoInspeccion = 'ACEPTADA' | 'OBSERVADA' | 'RECHAZADA';

export interface InspeccionRecepcion {
  id: number;
  receipt: {
    id: number;
    receiptNumber: string;
    receivedAt: string;
    createdAt?: string;
    notes?: string | null;
  } | null;
  product: ProductoCalidad | null;
  result: string;
  acceptedQuantity: number;
  rejectedQuantity: number;
  inspectedAt: string;
  observations?: string | null;
}

export interface NuevaInspeccion {
  result: ResultadoInspeccion;
  acceptedQuantity: number;
  rejectedQuantity: number;
  observations?: string;
}

export interface RecepcionCompraItem {
  id: number;
  product: ProductoCalidad;
  quantity: number;
  unitCost: number;
}

export interface RecepcionCompraResumen {
  id: number;
  receiptNumber: string;
  receivedAt: string;
  notes?: string | null;
  orderId: number;
  orderCode: string;
  items: RecepcionCompraItem[];
}

/**
 * Reconstruye las recepciones de compra a partir de las órdenes recibidas o
 * parciales y sus recepciones.
 *
 * No se usa `getAllReceptions` de `recepcionServicio` porque ese endpoint
 * devuelve recepciones de vehículos (otra entidad y otro dominio); sus IDs no
 * corresponden a `RecepcionCompra` y el endpoint de inspecciones respondería
 * 404. Todo es lectura y requiere COMPRAS:VER.
 */
export const listarRecepcionesCompra = async (): Promise<RecepcionCompraResumen[]> => {
  const orders = await getPurchases();
  const withReceipts = orders.filter((order) => ['RECIBIDA', 'PARCIAL'].includes(order.status));
  const groups = await Promise.all(
    withReceipts.map(async (order) => {
      try {
        const receipts = await getReceptions(order.id);
        return receipts.map<RecepcionCompraResumen>((receipt) => ({
          id: receipt.id,
          receiptNumber: receipt.receiptNumber,
          receivedAt: receipt.receivedAt,
          notes: receipt.notes,
          orderId: order.id,
          orderCode: order.code,
          items: (receipt.items ?? []).map((item) => ({
            id: item.id,
            product: item.product,
            quantity: item.quantity,
            unitCost: item.unitCost,
          })),
        }));
      } catch {
        // Una orden sin acceso o sin recepciones no debe tumbar el selector.
        return [];
      }
    }),
  );
  return groups
    .flat()
    .sort((a, b) => new Date(b.receivedAt).getTime() - new Date(a.receivedAt).getTime());
};

/** Inspecciones registradas en una recepción de compra. Requiere COMPRAS:VER. */
export const listarInspecciones = (receiptId: number) =>
  api
    .get<InspeccionRecepcion[]>(`/recepciones/${receiptId}/inspecciones`)
    .then((response) => response.data);

/** Registra la inspección de un producto de la recepción. Requiere COMPRAS:RECEPCIONAR. */
export const registrarInspeccion = (
  receiptId: number,
  productId: number,
  payload: NuevaInspeccion,
) =>
  api
    .post<InspeccionRecepcion>(
      `/recepciones/${receiptId}/inspecciones/producto/${productId}`,
      payload,
    )
    .then((response) => response.data);

/**
 * Actualiza una inspección existente de la recepción.
 *
 * No cambia el producto inspeccionado ni el stock. Requiere COMPRAS:RECEPCIONAR.
 */
export const updateInspection = (
  receiptId: number,
  id: number,
  payload: NuevaInspeccion,
) =>
  api
    .put<InspeccionRecepcion>(`/recepciones/${receiptId}/inspecciones/${id}`, payload)
    .then((response) => response.data);

/** Elimina definitivamente una inspección. Requiere COMPRAS:RECEPCIONAR. */
export const deleteInspection = (receiptId: number, id: number) =>
  api
    .delete<void>(`/recepciones/${receiptId}/inspecciones/${id}`)
    .then(() => undefined);
