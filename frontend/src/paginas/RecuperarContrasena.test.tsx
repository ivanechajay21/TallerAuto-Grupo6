import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import type { Mock } from 'vitest';
import RecuperarContrasena from './RecuperarContrasena';
import { forgotPassword } from '../servicios/autenticacionServicio';

vi.mock('../servicios/autenticacionServicio', () => ({
  forgotPassword: vi.fn(),
}));

vi.mock('../componentes/BotonTema', () => ({ default: () => null }));

function renderPage() {
  return render(
    <MemoryRouter>
      <RecuperarContrasena />
    </MemoryRouter>
  );
}

describe('RecuperarContrasena', () => {
  beforeEach(() => {
    (forgotPassword as Mock).mockReset();
  });

  it('envía el enlace de recuperación y confirma en pantalla', async () => {
    (forgotPassword as Mock).mockResolvedValue({ message: 'Correo enviado.' });
    renderPage();
    const user = userEvent.setup();

    const email = screen.getByLabelText(/Correo electrónico/i);
    expect(email).toHaveAttribute('type', 'email');
    expect(email).toHaveAttribute('autocomplete', 'email');

    await user.type(email, 'ana@taller.com');
    await user.click(
      screen.getByRole('button', { name: /Enviar enlace de recuperación/i })
    );

    expect(forgotPassword).toHaveBeenCalledWith('ana@taller.com');
    expect(await screen.findByText('Revisa tu correo')).toBeInTheDocument();
    expect(screen.getByText('ana@taller.com')).toBeInTheDocument();
  });

  it('muestra un error accesible cuando el envío falla', async () => {
    (forgotPassword as Mock).mockRejectedValue(new Error('offline'));
    renderPage();
    const user = userEvent.setup();

    const email = screen.getByLabelText(/Correo electrónico/i);
    await user.type(email, 'ana@taller.com');
    await user.click(
      screen.getByRole('button', { name: /Enviar enlace de recuperación/i })
    );

    expect(await screen.findByRole('alert')).toHaveTextContent(
      /No se pudo procesar la solicitud/i
    );
    expect(email).toHaveAttribute('aria-invalid', 'true');
    expect(email).toHaveAttribute(
      'aria-describedby',
      'recuperar-email-hint recuperar-error'
    );
  });
});
