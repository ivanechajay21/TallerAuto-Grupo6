import api from './api';

export interface MonitoreoAplicacion {
  uptimeSegundos: number;
  cpu: number;
  memoriaUsada: number;
  memoriaMaxima: number;
  memoriaLibre: number;
}

export interface MonitoreoBaseDatos {
  conexionesActivas: number;
  conexionesMaximas: number;
  conexionesLibres: number;
  conexionesPendientes: number;
}

export interface MonitoreoHttp {
  peticionesTotales: number;
  errores5xx: number;
  errores4xx: number;
  latenciaPromedioMs: number;
  latenciaMaximaMs: number;
}

export interface MonitoreoResumen {
  timestamp: string;
  estado: string;
  componentes: Record<string, string>;
  aplicacion: MonitoreoAplicacion;
  basedatos: MonitoreoBaseDatos;
  http: MonitoreoHttp;
}

export const getMonitoreoResumen = async (): Promise<MonitoreoResumen> => {
  const response = await api.get<MonitoreoResumen>('/monitoreo/resumen');
  return response.data;
};
