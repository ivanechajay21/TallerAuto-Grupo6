import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import type { Mock } from 'vitest';
import RegistroUsuario from './RegistroUsuario';
import { registrarCuenta } from '../servicios/autenticacionServicio';

vi.mock('../servicios/autenticacionServicio', () => ({
  registrarCuenta: vi.fn(),
}));

function renderModal(onClose = vi.fn()) {
  return render(<RegistroUsuario open onClose={onClose} />);
}

async function completarFormulario(
  user: ReturnType<typeof userEvent.setup>,
  password = 'ClaveSegura1!',
  confirm = password
) {
  await user.type(screen.getByLabelText(/Nombres/i), 'Juan');
  await user.type(screen.getByLabelText(/Apellidos/i), 'Perez');
  await user.type(screen.getByLabelText(/Usuario/i), 'juan');
  await user.type(screen.getByLabelText(/Correo electrónico/i), 'juan@example.com');
  await user.click(screen.getByRole('button', { name: /Mecánico/i }));
  await user.type(screen.getByLabelText(/^Contraseña/), password);
  await user.type(screen.getByLabelText(/Confirmar contraseña/i), confirm);
}

describe('RegistroUsuario', () => {
  beforeEach(() => {
    (registrarCuenta as Mock).mockReset();
  });

  it('no renderiza nada cuando está cerrado', () => {
    render(<RegistroUsuario open={false} onClose={vi.fn()} />);

    expect(screen.queryByRole('heading', { name: 'Crear cuenta' })).not.toBeInTheDocument();
  });

  it('muestra el formulario y los tres roles permitidos', () => {
    renderModal();

    expect(screen.getByRole('heading', { name: 'Crear cuenta' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Mecánico/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Almacenero/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Recepcionista/i })).toBeInTheDocument();
    expect(screen.getByText(/Al menos 12 caracteres/i)).toBeInTheDocument();
  });

  it('bloquea el registro si la contraseña no cumple la política', async () => {
    const user = userEvent.setup();
    renderModal();

    await completarFormulario(user, 'corta', 'corta');
    await user.click(screen.getByRole('button', { name: /Crear cuenta/i }));

    expect(
      await screen.findByText(/debe cumplir todos los requisitos de seguridad/i)
    ).toBeInTheDocument();
    expect(registrarCuenta).not.toHaveBeenCalled();
  });

  it('bloquea el registro si las contraseñas no coinciden', async () => {
    const user = userEvent.setup();
    renderModal();

    await completarFormulario(user, 'ClaveSegura1!', 'OtraClave1!');
    await user.click(screen.getByRole('button', { name: /Crear cuenta/i }));

    expect(screen.getAllByText(/no coinciden/i).length).toBeGreaterThan(0);
    const confirm = screen.getByLabelText(/Confirmar contraseña/i);
    expect(confirm).toHaveAttribute('aria-invalid', 'true');
    expect(confirm).toHaveAttribute('aria-describedby', 'registro-confirm-error');
    expect(registrarCuenta).not.toHaveBeenCalled();
  });

  it('registra la cuenta y muestra las instrucciones de verificación', async () => {
    (registrarCuenta as Mock).mockResolvedValue({
      message: 'Cuenta creada. Revisa tu correo.',
      email: 'juan@example.com',
      correoEnviado: true,
    });
    const user = userEvent.setup();
    renderModal();

    await completarFormulario(user);
    await user.click(screen.getByRole('button', { name: /Crear cuenta/i }));

    expect(await screen.findByText(/Tu cuenta está pendiente de aprobación/i)).toBeInTheDocument();
    expect(screen.getByText('juan@example.com')).toBeInTheDocument();
    expect(registrarCuenta).toHaveBeenCalledWith(
      expect.objectContaining({
        username: 'juan',
        roleName: 'ROLE_MECHANIC',
        password: 'ClaveSegura1!',
      })
    );
  });

  it('muestra el mensaje del backend cuando el correo ya existe', async () => {
    (registrarCuenta as Mock).mockRejectedValue({
      response: { data: { message: 'El correo ya está registrado' } },
    });
    const user = userEvent.setup();
    renderModal();

    await completarFormulario(user);
    await user.click(screen.getByRole('button', { name: /Crear cuenta/i }));

    expect(await screen.findByText('El correo ya está registrado')).toBeInTheDocument();
  });
});
