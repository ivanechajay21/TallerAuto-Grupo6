import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import type { Mock } from 'vitest';
import RestablecerContrasena from './RestablecerContrasena';
import { resetPassword } from '../servicios/autenticacionServicio';
import { ToastProvider } from '../componentes/interfaz/Avisos';

vi.mock('../servicios/autenticacionServicio', () => ({
  resetPassword: vi.fn(),
}));

vi.mock('../componentes/BotonTema', () => ({ default: () => null }));

function renderPage(path = '/restablecer-contrasena?token=abc123') {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <ToastProvider>
        <Routes>
          <Route path="/restablecer-contrasena" element={<RestablecerContrasena />} />
          <Route path="/acceso" element={<p>Acceso</p>} />
        </Routes>
      </ToastProvider>
    </MemoryRouter>
  );
}

describe('RestablecerContrasena', () => {
  beforeEach(() => {
    (resetPassword as Mock).mockReset();
  });

  it('pide un enlace nuevo cuando la URL no trae token', () => {
    renderPage('/restablecer-contrasena');

    expect(screen.getByText('Enlace inválido')).toBeInTheDocument();
    expect(
      screen.getByRole('link', { name: /Solicitar nuevo enlace/i })
    ).toBeInTheDocument();
  });

  it('valida la longitud mínima y marca el campo como inválido', async () => {
    renderPage();
    const user = userEvent.setup();

    await user.type(screen.getByLabelText(/Nueva contraseña/i), 'corta');
    await user.type(screen.getByLabelText(/Confirmar contraseña/i), 'corta');
    await user.click(screen.getByRole('button', { name: /Guardar nueva contraseña/i }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      /al menos 6 caracteres/i
    );
    expect(screen.getByLabelText(/Nueva contraseña/i)).toHaveAttribute(
      'aria-invalid',
      'true'
    );
    expect(resetPassword).not.toHaveBeenCalled();
  });

  it('avisa de la confirmación distinta y describe el error en el campo', async () => {
    renderPage();
    const user = userEvent.setup();

    await user.type(screen.getByLabelText(/Nueva contraseña/i), 'Clave123!');
    await user.type(screen.getByLabelText(/Confirmar contraseña/i), 'OtraClave1!');
    await user.click(screen.getByRole('button', { name: /Guardar nueva contraseña/i }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Las contraseñas no coinciden.'
    );
    const confirm = screen.getByLabelText(/Confirmar contraseña/i);
    expect(confirm).toHaveAttribute('aria-invalid', 'true');
    expect(confirm).toHaveAttribute('aria-describedby', 'restablecer-error');
    expect(resetPassword).not.toHaveBeenCalled();
  });

  it('guarda la nueva contraseña cuando los datos son válidos', async () => {
    (resetPassword as Mock).mockResolvedValue({ message: 'ok' });
    renderPage();
    const user = userEvent.setup();

    await user.type(screen.getByLabelText(/Nueva contraseña/i), 'Clave123!');
    await user.type(screen.getByLabelText(/Confirmar contraseña/i), 'Clave123!');
    await user.click(screen.getByRole('button', { name: /Guardar nueva contraseña/i }));

    await waitFor(() =>
      expect(resetPassword).toHaveBeenCalledWith('abc123', 'Clave123!')
    );
  });
});
