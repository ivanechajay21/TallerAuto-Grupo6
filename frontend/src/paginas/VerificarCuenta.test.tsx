import { render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import type { Mock } from 'vitest';
import VerificarCuenta from './VerificarCuenta';
import { verificarCuenta } from '../servicios/autenticacionServicio';

vi.mock('../servicios/autenticacionServicio', () => ({
  verificarCuenta: vi.fn(),
}));

vi.mock('../componentes/BotonTema', () => ({ default: () => null }));

function renderPage(path = '/verificar-cuenta?token=abc123') {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/verificar-cuenta" element={<VerificarCuenta />} />
      </Routes>
    </MemoryRouter>
  );
}

describe('VerificarCuenta', () => {
  beforeEach(() => {
    (verificarCuenta as Mock).mockReset();
  });

  it('confirma el correo y deja la cuenta pendiente de aprobación', async () => {
    (verificarCuenta as Mock).mockResolvedValue({
      message: 'Correo verificado correctamente. Tu cuenta queda pendiente de aprobación por un administrador.',
    });

    renderPage();

    expect(await screen.findByText('Correo verificado')).toBeInTheDocument();
    expect(
      screen.getByText(/pendiente de aprobación/i)
    ).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Volver al inicio de sesión/i })).toBeInTheDocument();
    expect(verificarCuenta).toHaveBeenCalledWith('abc123');
  });

  it('muestra el error cuando el enlace expiró', async () => {
    (verificarCuenta as Mock).mockRejectedValue({
      response: { data: { message: 'El enlace expiró o ya fue utilizado.' } },
    });

    renderPage();

    expect(
      await screen.findByText('El enlace expiró o ya fue utilizado.')
    ).toBeInTheDocument();
    expect(
      screen.getByRole('link', { name: /Volver al inicio de sesión/i })
    ).toBeInTheDocument();
  });

  it('avisa cuando el enlace no trae token', async () => {
    renderPage('/verificar-cuenta');

    expect(await screen.findByText(/enlace está incompleto/i)).toBeInTheDocument();
    expect(verificarCuenta).not.toHaveBeenCalled();
  });
});
