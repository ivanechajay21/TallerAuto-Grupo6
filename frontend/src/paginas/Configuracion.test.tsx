import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import Configuracion from './Configuracion';
import { ToastProvider } from '../componentes/interfaz/Avisos';

vi.mock('../contexto/ContextoConfiguracion', () => ({
  useShopSettings: () => ({
    settings: {
      tallerNombre: 'Taller Los Mecánicos',
      tallerRuc: '20123456789',
      tallerDireccion: 'Av. Principal 123',
      tallerTelefono: '(01) 555-1234',
      tallerCorreo: 'taller@correo.com',
      tallerHorario: 'Lun–Sáb 8:00 am – 7:00 pm',
      tallerLogo: '',
      correoTipo: 'GMAIL',
      correoRemitente: 'notificaciones@taller.com',
      smtpHost: 'smtp.gmail.com',
      smtpPuerto: 587,
      smtpSeguridad: 'STARTTLS',
      notifConfirmacionCita: true,
      notifRecordatorio: true,
      notifVehiculoListo: true,
      notifAlertasInventario: true,
    },
    loading: false,
    error: null,
    refresh: vi.fn(),
    save: vi.fn(),
  }),
}));

vi.mock('../contexto/ContextoPermisos', () => ({
  usePermissions: () => ({ hasPermission: () => true }),
}));

vi.mock('../servicios/configuracionServicio', () => ({
  getCatalog: vi.fn(),
  createCatalogItem: vi.fn(),
  updateCatalogItem: vi.fn(),
  deleteCatalogItem: vi.fn(),
  getAllServicesCatalog: vi.fn(),
  createServiceCatalog: vi.fn(),
  updateServiceCatalog: vi.fn(),
  deleteServiceCatalog: vi.fn(),
  testEmailConfiguration: vi.fn(),
  CATALOG_TIPOS: [],
}));

function renderPage() {
  return render(
    <ToastProvider>
      <Configuracion />
    </ToastProvider>
  );
}

describe('Configuracion', () => {
  it('agrupa los datos del taller en secciones claras', () => {
    renderPage();

    expect(screen.getByText('Identidad del taller')).toBeInTheDocument();
    expect(screen.getByText('Contacto')).toBeInTheDocument();
    expect(screen.getByText('Operación')).toBeInTheDocument();

    expect(screen.getByLabelText(/Nombre del taller/)).toHaveValue('Taller Los Mecánicos');
    expect(screen.getByLabelText(/RUC/)).toHaveValue('20123456789');
    expect(screen.getByLabelText(/Dirección/)).toHaveValue('Av. Principal 123');
    expect(screen.getByLabelText(/Teléfono/)).toHaveValue('(01) 555-1234');
    expect(screen.getByLabelText(/Correo de contacto/)).toHaveValue('taller@correo.com');
    expect(screen.getByLabelText(/Horario de atención/)).toHaveValue(
      'Lun–Sáb 8:00 am – 7:00 pm'
    );
  });

  it('separa el correo saliente en cuenta de envío y servidor SMTP', async () => {
    renderPage();
    const user = userEvent.setup();

    await user.click(screen.getByRole('tab', { name: /Correo saliente/i }));

    expect(await screen.findByText('Cuenta de envío')).toBeInTheDocument();
    expect(
      screen.getByRole('heading', { name: 'Servidor SMTP' })
    ).toBeInTheDocument();
    expect(screen.getByRole('group', { name: 'Proveedor de correo' })).toBeInTheDocument();
    expect(screen.getByLabelText(/Correo del remitente/)).toHaveValue(
      'notificaciones@taller.com'
    );
    expect(screen.getByLabelText(/^Puerto/)).toHaveValue(587);
    expect(screen.getByLabelText('Seguridad')).toHaveValue('STARTTLS');
  });
});
