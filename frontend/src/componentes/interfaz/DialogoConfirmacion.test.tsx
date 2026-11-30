import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import ConfirmDialog from './DialogoConfirmacion';

describe('DialogoConfirmacion', () => {
  it('asocia el mensaje, enfoca Confirmar y restaura el foco al cerrarse', async () => {
    const onCancel = vi.fn();
    const disparador = document.createElement('button');
    disparador.textContent = 'Eliminar cliente';
    document.body.appendChild(disparador);
    disparador.focus();

    const { rerender } = render(
      <ConfirmDialog
        open
        title="Eliminar cliente"
        message="Esta acción no se puede deshacer."
        confirmLabel="Eliminar"
        onConfirm={() => {}}
        onCancel={onCancel}
      />
    );

    const dialogo = screen.getByRole('alertdialog');
    const mensaje = screen.getByText('Esta acción no se puede deshacer.');
    const confirmar = screen.getByRole('button', { name: 'Eliminar' });

    expect(dialogo).toHaveAttribute('aria-modal', 'true');
    expect(dialogo).toHaveAttribute('aria-describedby', mensaje.id);
    expect(document.body.style.overflow).toBe('hidden');
    await waitFor(() => expect(confirmar).toHaveFocus());

    rerender(
      <ConfirmDialog
        open={false}
        title="Eliminar cliente"
        message="Esta acción no se puede deshacer."
        confirmLabel="Eliminar"
        onConfirm={() => {}}
        onCancel={onCancel}
      />
    );

    expect(disparador).toHaveFocus();
    expect(document.body.style.overflow).toBe('');
    disparador.remove();
  });

  it('cierra con Escape y con el botón Cancelar sin confirmar', () => {
    const onCancel = vi.fn();
    const onConfirm = vi.fn();

    render(
      <ConfirmDialog
        open
        title="Eliminar repuesto"
        message="Se quitará del catálogo."
        onConfirm={onConfirm}
        onCancel={onCancel}
      />
    );

    fireEvent.keyDown(window, { key: 'Escape' });
    expect(onCancel).toHaveBeenCalledTimes(1);

    fireEvent.click(screen.getByRole('button', { name: 'Cancelar' }));
    expect(onCancel).toHaveBeenCalledTimes(2);
    expect(onConfirm).not.toHaveBeenCalled();
  });

  it('atrapa Tab y Shift+Tab dentro del diálogo', async () => {
    render(
      <ConfirmDialog
        open
        title="Eliminar orden"
        message="La orden se eliminará definitivamente."
        onConfirm={() => {}}
        onCancel={() => {}}
      />
    );

    const confirmar = screen.getByRole('button', { name: 'Eliminar' });
    const cerrar = screen.getByRole('button', { name: 'Cerrar' });

    await waitFor(() => expect(confirmar).toHaveFocus());

    fireEvent.keyDown(window, { key: 'Tab' });
    expect(cerrar).toHaveFocus();

    fireEvent.keyDown(window, { key: 'Tab', shiftKey: true });
    expect(confirmar).toHaveFocus();
  });
});
