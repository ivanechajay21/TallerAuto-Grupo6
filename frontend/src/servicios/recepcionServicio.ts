import api from './api';

export interface DamageRequest {
  zone: string;
  zoneLabel: string;
  damageType: string;
  severity: string;
  description?: string;
  observation?: string;
  photoIndex?: number;
}

export interface ReceptionRequest {
  vehicleId: number;
  mileage?: number;
  fuelLevel?: string;
  exteriorState?: string;
  generalState?: string;
  accessories: string[];
  customerSymptoms?: string;
  observations?: string;
  damages: DamageRequest[];
}

/** Estados posibles de una recepción de vehículo. */
export type ReceptionStatus = 'RECIBIDO' | 'CON_ORDEN' | 'ENTREGADO' | 'ANULADA';

/** Datos de inspección editables de una recepción. Los campos omitidos conservan su valor. */
export interface UpdateReceptionRequest {
  mileage?: number;
  fuelLevel?: string;
  exteriorState?: string;
  generalState?: string;
  accessories?: string[];
  customerSymptoms?: string;
  observations?: string;
}

export interface Reception {
  id: number;
  code: string;
  status: ReceptionStatus;
  receptionDate: string;
  mileage?: number;
  fuelLevel?: string;
  exteriorState?: string;
  generalState?: string;
  accessories: string[];
  customerSymptoms?: string;
  observations?: string;
  workOrderNumber?: string;
  vehicle: {
    id: number;
    code?: string;
    plate: string;
    brand: string;
    model: string;
    year?: number;
    color?: string;
    customer?: {
      id: number;
      code?: string;
      firstName: string;
      lastName: string;
      documentNumber: string;
      phone?: string;
    };
  };
  receivedByName?: string;
  damages: {
    id: number;
    zone: string;
    zoneLabel: string;
    damageType: string;
    severity?: string;
    description?: string;
    observation?: string;
    photoUrl?: string;
  }[];
  photos: { id: number; category: string; photoUrl: string }[];
}

export const createReception = async (data: ReceptionRequest, photos: File[]) => {
  const form = new FormData();
  form.append('data', new Blob([JSON.stringify(data)], { type: 'application/json' }));
  photos.forEach((file) => form.append('photos', file));
  const response = await api.post('/recepciones', form);
  return response.data as Reception;
};

export const emitOrderFromReception = async (receptionId: number) => {
  const response = await api.post(`/recepciones/${receptionId}/emitir-orden`);
  return response.data as { message: string; workOrderId: number; orderNumber: string };
};

export const getAllReceptions = async (): Promise<Reception[]> => {
  const response = await api.get('/recepciones');
  return response.data;
};

export const getReceptionById = async (id: number): Promise<Reception> => {
  const response = await api.get(`/recepciones/${id}`);
  return response.data;
};

export const getReceptionsByVehicle = async (vehicleId: number): Promise<Reception[]> => {
  const response = await api.get(`/recepciones/vehiculo/${vehicleId}`);
  return response.data;
};

/** Actualiza los datos de inspección de una recepción abierta (sin orden de trabajo). */
export const updateReception = async (id: number, payload: UpdateReceptionRequest): Promise<Reception> => {
  const response = await api.put(`/recepciones/${id}`, payload);
  return response.data;
};

/** Anula una recepción sin orden de trabajo. La operación es idempotente. */
export const annulReception = async (id: number): Promise<Reception> => {
  const response = await api.patch(`/recepciones/${id}/anular`);
  return response.data;
};

/**
 * Registra la entrega del vehículo de una recepción con orden cerrada.
 * Requiere que la recepción esté CON_ORDEN y la orden FINALIZADO o ENTREGADO.
 */
export const deliverReception = async (id: number): Promise<Reception> => {
  const response = await api.patch(`/recepciones/${id}/entregar`);
  return response.data;
};