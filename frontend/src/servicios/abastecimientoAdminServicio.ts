import api from './api';
import type { Payable, PurchaseRequest } from './comprasServicio';

/** Datos mínimos de la política devuelta por el cambio de estado. */
export interface PolicyStatusResult {
  id: number;
  active: boolean;
}

/** Línea editable de una solicitud de compra. */
export interface PurchaseRequestItemPayload {
  productId: number;
  quantity: number;
}

/** Datos editables de una solicitud de compra pendiente. */
export interface UpdatePurchaseRequestPayload {
  notes?: string;
  items: PurchaseRequestItemPayload[];
}

/** Datos editables de una cuenta por pagar pendiente o parcial. */
export interface UpdatePayablePayload {
  number: string;
  issueDate: string;
  dueDate: string;
  total: number;
}

/**
 * Activa o desactiva una política de reposición.
 * El backend solo devuelve las políticas activas en el listado, por lo que una
 * desactivación equivale a "eliminarla" desde la UI.
 */
export const setPolicyActive = (id: number, active: boolean) =>
  api
    .patch<PolicyStatusResult>(`/reposicion/politicas/${id}/estado`, null, {
      params: { active },
    })
    .then((r) => r.data);

/** Elimina un pronóstico de demanda del período. */
export const deleteForecast = (id: number) =>
  api.delete(`/planificacion-abastecimiento/pronosticos/${id}`);

/**
 * Actualiza una solicitud de compra pendiente.
 * Requiere COMPRAS:EDITAR; reemplaza notas y líneas en el backend.
 */
export const updatePurchaseRequest = (id: number, payload: UpdatePurchaseRequestPayload) =>
  api.put<PurchaseRequest>(`/reposicion/solicitudes/${id}`, payload).then((r) => r.data);

/**
 * Actualiza una cuenta por pagar pendiente o parcial, con o sin pagos registrados.
 * El total no puede ser menor a lo pagado; la orden de compra asociada no se
 * modifica y el backend recalcula el saldo y el estado. Requiere COMPRAS:EDITAR.
 */
export const updatePayable = (id: number, payload: UpdatePayablePayload) =>
  api.put<Payable>(`/cuentas-por-pagar/${id}`, payload).then((r) => r.data);
