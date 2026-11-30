import api, { ensureCsrf } from './api';

export interface SolicitudDemoPayload {
  nombre: string;
  taller: string;
  whatsapp: string;
  email: string;
  plan?: string;
  mensaje?: string;
}

export interface SolicitudDemoResult {
  id: number;
  message: string;
}

/** Registra una solicitud comercial de demostración desde el login público. */
export const crearSolicitudDemo = async (
  payload: SolicitudDemoPayload
): Promise<SolicitudDemoResult> => {
  await ensureCsrf();
  const response = await api.post('/publico/solicitudes-demo', payload);
  return response.data as SolicitudDemoResult;
};
