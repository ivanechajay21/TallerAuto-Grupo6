import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import type { Mock } from 'vitest';
import Users from './Usuarios';
import { ToastProvider } from '../componentes/interfaz/Avisos';
import { getPaginatedUsers, deleteUser, getOnlineUsers } from '../servicios/usuariosServicio';
import { getRoles } from '../servicios/rolesServicio';
import { getCurrentUser } from '../servicios/autenticacionServicio';

// Permisos simulados: el módulo real consulta al backend; aquí se controla qué
// acciones puede ver el usuario para comprobar el gating de la UI.
const permisos = vi.hoisted(() => ({ codes: ['USUARIOS:CAMBIAR_ESTADO'] as string[] }));

vi.mock('../contexto/ContextoPermisos', () => ({
  usePermissions: () => ({
    permissions: permisos.codes,
    loading: false,
    hasPermission: (code: string) => permisos.codes.includes(code),
    hasAny: (codes: string[]) => codes.some((code) => permisos.codes.includes(code)),
    refresh: async () => {},
  }),
}));

vi.mock('../servicios/usuariosServicio', () => ({
  getPaginatedUsers: vi.fn(),
  getUserById: vi.fn(),
  updateUser: vi.fn(),
  setUserActive: vi.fn(),
  deleteUser: vi.fn(),
  createUser: vi.fn(),
  getOnlineUsers: vi.fn(),
}));

vi.mock('../servicios/rolesServicio', () => ({ getRoles: vi.fn() }));
vi.mock('../servicios/autenticacionServicio', () => ({ getCurrentUser: vi.fn() }));

const admin = {
  id: 1,
  name: 'Ana',
  lastName: 'Administradora',
  username: 'ana',
  email: 'ana@sigtm.test',
  active: true,
  roleName: 'ROLE_ADMIN',
};

const mecanico = {
  id: 2,
  name: 'Luis',
  lastName: 'Mecánico',
  username: 'luis',
  email: 'luis@sigtm.test',
  active: true,
  roleName: 'ROLE_MECHANIC',
};

const inactivo = {
  id: 3,
  name: 'Marta',
  lastName: 'Inactiva',
  username: 'marta',
  email: 'marta@sigtm.test',
  active: false,
  roleName: 'ROLE_RECEPTIONIST',
};

function renderUsers() {
  return render(
    <ToastProvider>
      <Users />
    </ToastProvider>
  );
}

describe('Users (usuarios) · baja lógica', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    permisos.codes = ['USUARIOS:CAMBIAR_ESTADO'];

    (getCurrentUser as Mock).mockReturnValue({
      id: admin.id,
      username: admin.username,
      email: admin.email,
      roles: ['ROLE_ADMIN'],
      name: admin.name,
      lastName: admin.lastName,
      roleName: admin.roleName,
      type: 'Bearer',
    });
    (getRoles as Mock).mockResolvedValue([]);
    (getOnlineUsers as Mock).mockResolvedValue([]);
    (getPaginatedUsers as Mock).mockResolvedValue({
      content: [admin, mecanico, inactivo],
      page: 1,
      size: 10,
      totalElements: 3,
      totalPages: 1,
      summary: { total: 3, active: 2, inactive: 1 },
    });
    (deleteUser as Mock).mockResolvedValue({ ...mecanico, active: false });
  });

  it('muestra Eliminar solo en usuarios activos que no son el propio usuario', async () => {
    renderUsers();

    expect(await screen.findByText('Luis Mecánico')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Eliminar luis' })).toBeInTheDocument();
    // No aparece para la propia cuenta ni para una cuenta ya inactiva.
    expect(screen.queryByRole('button', { name: 'Eliminar ana' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Eliminar marta' })).not.toBeInTheDocument();
  });

  it('pide confirmación, llama a deleteUser y recarga la lista', async () => {
    const user = userEvent.setup();
    renderUsers();
    await screen.findByText('Luis Mecánico');

    await user.click(screen.getByRole('button', { name: 'Eliminar luis' }));

    const dialogo = await screen.findByRole('alertdialog');
    expect(within(dialogo).getByRole('heading', { name: 'Eliminar usuario' })).toBeInTheDocument();
    // El mensaje aclara que es una baja lógica y que la cuenta podrá reactivarse.
    expect(within(dialogo).getByText(/baja lógica/i)).toBeInTheDocument();
    expect(within(dialogo).getByText(/podrá reactivarse/i)).toBeInTheDocument();

    await user.click(within(dialogo).getByRole('button', { name: 'Eliminar usuario' }));

    await waitFor(() => expect(deleteUser).toHaveBeenCalledWith(mecanico.id));
    await waitFor(() => expect(getPaginatedUsers).toHaveBeenCalledTimes(2));
    expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument();
  });

  it('oculta la acción si falta USUARIOS:CAMBIAR_ESTADO', async () => {
    permisos.codes = [];
    renderUsers();

    expect(await screen.findByText('Luis Mecánico')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /^Eliminar / })).not.toBeInTheDocument();
  });

  it('oculta Eliminar sobre otro administrador si quien opera no es administrador', async () => {
    (getCurrentUser as Mock).mockReturnValue({
      id: 4,
      username: 'gestor',
      email: 'gestor@sigtm.test',
      roles: ['ROLE_MANAGER'],
      name: 'Gloria',
      lastName: 'Gestora',
      roleName: 'ROLE_MANAGER',
      type: 'Bearer',
    });
    renderUsers();

    expect(await screen.findByText('Luis Mecánico')).toBeInTheDocument();
    // Ana es administradora: solo otro administrador puede darla de baja.
    expect(screen.queryByRole('button', { name: 'Eliminar ana' })).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Eliminar luis' })).toBeInTheDocument();
  });
});
