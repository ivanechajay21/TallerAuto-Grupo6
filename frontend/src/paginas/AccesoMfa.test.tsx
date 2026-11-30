import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import type { Mock } from 'vitest';
import AccesoMfa from './AccesoMfa';
import { verifyMfa } from '../servicios/autenticacionServicio';
import { ToastProvider } from '../componentes/interfaz/Avisos';

vi.mock('../servicios/autenticacionServicio', () => ({
  verifyMfa: vi.fn(),
  configurarMfa: vi.fn(),
  activarMfa: vi.fn(),
}));

vi.mock('../componentes/BotonTema', () => ({ default: () => null }));

function renderMfa() {
  return render(
    <MemoryRouter>
      <ToastProvider>
        <AccesoMfa />
      </ToastProvider>
    </MemoryRouter>
  );
}

describe('AccesoMfa', () => {
  beforeEach(() => {
    sessionStorage.clear();
    sessionStorage.setItem('mfaChallenge', 'desafio-de-prueba');
    (verifyMfa as Mock).mockReset();
    (verifyMfa as Mock).mockResolvedValue({ username: 'admin' });
  });

  it('verifica automáticamente al completar los 6 dígitos y muestra Confirmado', async () => {
    renderMfa();
    const user = userEvent.setup();

    await user.type(
      screen.getByLabelText(/Código de verificación de 6 dígitos/i),
      '123456'
    );

    await waitFor(() =>
      expect(verifyMfa).toHaveBeenCalledWith('desafio-de-prueba', '123456', true)
    );
    expect(await screen.findByText('Confirmado')).toBeInTheDocument();
    expect(screen.getByText(/Acceso verificado/i)).toBeInTheDocument();
  });

  it('muestra el error, limpia el código y permite reintentar cuando el TOTP es inválido', async () => {
    (verifyMfa as Mock).mockRejectedValue({
      response: { data: { message: 'Código inválido o expirado' } },
    });
    renderMfa();
    const user = userEvent.setup();
    const input = screen.getByLabelText(/Código de verificación de 6 dígitos/i);

    await user.type(input, '000000');

    expect(await screen.findByText('Código inválido o expirado')).toBeInTheDocument();
    expect(
      screen.getByLabelText(/Código de verificación de 6 dígitos/i)
    ).toHaveValue('');
    expect(screen.getByText('Verificación en dos pasos')).toBeInTheDocument();
  });

  it('permite verificar con un código de recuperación', async () => {
    renderMfa();
    const user = userEvent.setup();

    await user.click(
      screen.getByRole('button', { name: /Usar un código de recuperación/i })
    );
    await user.type(screen.getByLabelText(/Código de recuperación/i), 'ABCD-EFGH');
    await user.click(screen.getByRole('button', { name: /Verificar código/i }));

    await waitFor(() =>
      expect(verifyMfa).toHaveBeenCalledWith('desafio-de-prueba', 'ABCD-EFGH', true)
    );
  });
});
