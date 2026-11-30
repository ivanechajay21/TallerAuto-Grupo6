import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import type { Mock } from 'vitest';
import Appointments from './Citas';
import {
  createAppointment,
  getPaginatedAppointments,
  updateAppointment,
  updateAppointmentStatus,
} from '../servicios/citasServicio';
import { getAllCustomers } from '../servicios/clientesServicio';
import { getVehiclesByCustomer } from '../servicios/vehiculosServicio';
import { getMechanics } from '../servicios/usuariosServicio';
import { ToastProvider } from '../componentes/interfaz/Avisos';
import type { AppointmentQuery } from '../servicios/citasServicio';

vi.mock('../servicios/citasServicio', () => ({
  getPaginatedAppointments: vi.fn(),
  updateAppointmentStatus: vi.fn(),
  createAppointment: vi.fn(),
  getAppointmentsByDate: vi.fn(),
  updateAppointment: vi.fn(),
  deleteAppointment: vi.fn(),
}));
vi.mock('../servicios/clientesServicio', () => ({ getAllCustomers: vi.fn() }));
vi.mock('../servicios/vehiculosServicio', () => ({ getVehiclesByCustomer: vi.fn() }));
vi.mock('../servicios/ordenesTrabajoServicio', () => ({ createWorkOrder: vi.fn() }));
vi.mock('../servicios/usuariosServicio', () => ({ getMechanics: vi.fn() }));

const fechaRelativa = (dias: number) => {
  const fecha = new Date();
  fecha.setDate(fecha.getDate() + dias);
  const year = fecha.getFullYear();
  const month = String(fecha.getMonth() + 1).padStart(2, '0');
  const day = String(fecha.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
};

const appointments = [
  {
    id: 1,
    appointmentDate: fechaRelativa(-1),
    appointmentTime: '09:00',
    requestedService: 'Mantenimiento preventivo',
    status: 'PENDING',
    customer: { id: 1, firstName: 'Ana', lastName: 'Pérez', documentNumber: '12345678' },
    vehicle: { id: 1, plate: 'ABC-123', brand: 'Toyota', model: 'Corolla' },
    mechanic: { id: 5, name: 'Mario', lastName: 'Ruiz', fullName: 'Mario Ruiz' },
  },
  {
    id: 2,
    appointmentDate: fechaRelativa(1),
    appointmentTime: '11:30',
    requestedService: 'Cambio de frenos',
    status: 'CONFIRMED',
    customer: { id: 2, firstName: 'Luis', lastName: 'Ramos', documentNumber: '87654321' },
    vehicle: { id: 2, plate: 'XYZ-987', brand: 'Honda', model: 'Civic' },
  },
  {
    id: 3,
    appointmentDate: fechaRelativa(-30),
    appointmentTime: '10:00',
    requestedService: 'Diagnóstico general',
    status: 'COMPLETED',
    customer: { id: 1, firstName: 'Ana', lastName: 'Pérez', documentNumber: '12345678' },
    vehicle: { id: 1, plate: 'ABC-123', brand: 'Toyota', model: 'Corolla' },
  },
];

function renderPage() {
  return render(
    <MemoryRouter>
      <ToastProvider>
        <Appointments />
      </ToastProvider>
    </MemoryRouter>
  );
}

describe('Appointments (agenda)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    (getPaginatedAppointments as Mock).mockImplementation(async (query: AppointmentQuery = {}) => {
      const activeStatuses = ['PENDING', 'CONFIRMED', 'IN_PROCESS'];
      const tab = query.tab ?? 'proximas';
      const text = (query.search || '').toLowerCase().trim();
      let content = appointments.filter((appointment) => {
        const isActive = activeStatuses.includes(appointment.status);
        if (tab === 'proximas' ? !isActive : isActive) return false;
        if (query.status && query.status !== 'TODAS' && appointment.status !== query.status) return false;
        if (!text) return true;
        return (
          appointment.requestedService.toLowerCase().includes(text) ||
          `${appointment.customer.firstName} ${appointment.customer.lastName}`.toLowerCase().includes(text) ||
          appointment.vehicle.plate.toLowerCase().includes(text)
        );
      });
      return {
        content,
        page: 1,
        size: 10,
        totalElements: content.length,
        totalPages: 1,
        summary: {
          upcoming: appointments.filter((a) => activeStatuses.includes(a.status)).length,
          confirmed: appointments.filter((a) => a.status === 'CONFIRMED').length,
          inProcess: appointments.filter((a) => a.status === 'IN_PROCESS').length,
          completed: appointments.filter((a) => a.status === 'COMPLETED').length,
          history: appointments.filter((a) => !activeStatuses.includes(a.status)).length,
        },
      };
    });
    (getAllCustomers as Mock).mockResolvedValue([]);
    (getVehiclesByCustomer as Mock).mockResolvedValue([]);
    (getMechanics as Mock).mockResolvedValue([
      { id: 5, name: 'Mario', lastName: 'Ruiz', username: 'mruiz' },
      { id: 7, name: 'Lucía', lastName: 'Paz', username: 'lpaz' },
    ]);
    (updateAppointmentStatus as Mock).mockResolvedValue({ ...appointments[0], status: 'CONFIRMED' });
    (updateAppointment as Mock).mockResolvedValue({ ...appointments[0] });
    (createAppointment as Mock).mockResolvedValue({ ...appointments[0], id: 9 });
  });

  it('muestra las pestañas y separa próximas citas del historial', async () => {
    renderPage();

    expect(await screen.findByText('Mantenimiento preventivo')).toBeInTheDocument();
    expect(screen.getByText('Cambio de frenos')).toBeInTheDocument();
    expect(screen.queryByText('Diagnóstico general')).not.toBeInTheDocument();
    expect(screen.getByText('2 próximas')).toBeInTheDocument();
    expect(screen.getByRole('tab', { name: /Próximas citas/i })).toBeInTheDocument();

    await userEvent.setup().click(screen.getByRole('tab', { name: /Historial/i }));

    expect(await screen.findByText('Historial de citas')).toBeInTheDocument();
    expect(await screen.findByText('Diagnóstico general')).toBeInTheDocument();
    await waitFor(() => expect(screen.queryByText('Mantenimiento preventivo')).not.toBeInTheDocument());
  });

  it('filtra citas por texto', async () => {
    renderPage();
    const user = userEvent.setup();
    await screen.findByText('Mantenimiento preventivo');

    await user.type(screen.getByPlaceholderText('Buscar por servicio, cliente o placa...'), 'frenos');

    expect(await screen.findByText('Cambio de frenos')).toBeInTheDocument();
    await waitFor(() => expect(screen.queryByText('Mantenimiento preventivo')).not.toBeInTheDocument());
  });

  it('abre el formulario de nueva cita', async () => {
    renderPage();
    const user = userEvent.setup();
    await screen.findByText('Mantenimiento preventivo');

    await user.click(screen.getByRole('button', { name: /Nueva cita/i }));

    expect(screen.getByRole('dialog')).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Programar nueva cita' })).toBeInTheDocument();
    expect(screen.getByPlaceholderText('Buscar cliente...')).toBeInTheDocument();
  });

  it('abre la edición de una cita pendiente', async () => {
    renderPage();
    const user = userEvent.setup();
    await screen.findByText('Mantenimiento preventivo');

    await user.click(screen.getByRole('button', { name: /Editar cita de Ana Pérez/i }));

    expect(screen.getByRole('dialog')).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Editar cita' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Guardar cambios/i })).toBeInTheDocument();
  });

  it('bloquea el guardado cuando la fecha u hora de la cita ya pasaron', async () => {
    renderPage();
    const user = userEvent.setup();
    await screen.findByText('Mantenimiento preventivo');

    await user.click(screen.getByRole('button', { name: /Editar cita de Ana Pérez/i }));

    const form = document.getElementById('appointment-form');
    expect(form).not.toBeNull();
    fireEvent.submit(form!);

    expect(await screen.findByText('Horario no válido')).toBeInTheDocument();
    expect(
      screen.getByText('La fecha y la hora de la cita deben ser posteriores al momento actual.')
    ).toBeInTheDocument();
    expect(updateAppointment).not.toHaveBeenCalled();
  });

  it('muestra el mecánico asignado en la tarjeta de la cita', async () => {
    renderPage();

    expect(await screen.findByText('Mario Ruiz')).toBeInTheDocument();
  });

  it('precarga el mecánico actual al editar una cita', async () => {
    renderPage();
    const user = userEvent.setup();
    await screen.findByText('Mantenimiento preventivo');

    await user.click(screen.getByRole('button', { name: /Editar cita de Ana Pérez/i }));

    const selector = screen.getByLabelText('Mecánico asignado') as HTMLSelectElement;
    expect(selector.value).toBe('5');
    expect(screen.getByRole('option', { name: 'Mario Ruiz' })).toBeInTheDocument();
  });

  it('envía mechanicId al asignar un mecánico en una cita nueva', async () => {
    (getAllCustomers as Mock).mockResolvedValue([
      {
        id: 1,
        firstName: 'Ana',
        lastName: 'Pérez',
        documentNumber: '12345678',
        phone: '999888777',
        email: 'ana@taller.test',
        active: true,
      },
    ]);
    (getVehiclesByCustomer as Mock).mockResolvedValue([
      {
        id: 1,
        plate: 'ABC-123',
        brand: 'Toyota',
        model: 'Corolla',
        year: 2020,
        color: 'Blanco',
        active: true,
      },
    ]);

    renderPage();
    const user = userEvent.setup();
    await screen.findByText('Mantenimiento preventivo');

    await user.click(screen.getByRole('button', { name: /Nueva cita/i }));
    await user.click(screen.getByPlaceholderText('Buscar cliente...'));
    const clientButtons = await screen.findAllByRole('button', { name: /Ana Pérez.*12345678/i });
    await user.click(clientButtons[0]);
    await user.click(await screen.findByRole('button', { name: /ABC-123/ }));

    await user.click(screen.getByRole('button', { name: 'Mañana' }));
    fireEvent.change(document.querySelector('input[type="time"]')!, { target: { value: '10:00' } });
    await user.type(
      screen.getByPlaceholderText('Ej. Mantenimiento de 10,000 km'),
      'Alineación'
    );
    await screen.findByRole('option', { name: 'Lucía Paz' });
    await user.selectOptions(screen.getByLabelText('Mecánico asignado'), '7');

    await user.click(screen.getByRole('button', { name: /Programar cita/i }));

    await waitFor(() =>
      expect(createAppointment).toHaveBeenCalledWith(
        1,
        1,
        expect.objectContaining({ mechanicId: 7 })
      )
    );
  });

  it('permite quitar el mecánico de una cita al editarla', async () => {
    (getPaginatedAppointments as Mock).mockResolvedValue({
      content: [
        {
          id: 9,
          appointmentDate: fechaRelativa(2),
          appointmentTime: '09:00',
          requestedService: 'Alineación',
          status: 'PENDING',
          customer: { id: 1, firstName: 'Ana', lastName: 'Pérez', documentNumber: '12345678' },
          vehicle: { id: 1, plate: 'ABC-123', brand: 'Toyota', model: 'Corolla' },
          mechanic: { id: 5, name: 'Mario', lastName: 'Ruiz', fullName: 'Mario Ruiz' },
        },
      ],
      page: 1,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      summary: { upcoming: 1, confirmed: 0, inProcess: 0, completed: 0, history: 0 },
    });

    renderPage();
    const user = userEvent.setup();
    await screen.findByText('Alineación');

    await user.click(screen.getByRole('button', { name: /Editar cita de Ana Pérez/i }));
    await user.selectOptions(screen.getByLabelText('Mecánico asignado'), '');
    await user.click(screen.getByRole('button', { name: /Guardar cambios/i }));

    await waitFor(() =>
      expect(updateAppointment).toHaveBeenCalledWith(
        9,
        expect.objectContaining({ mechanicId: 0 })
      )
    );
  });
});
