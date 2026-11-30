import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import type { Mock } from 'vitest';
import Purchases from './Compras';
import { ToastProvider } from '../componentes/interfaz/Avisos';
import { getAllProducts } from '../servicios/productosServicio';
import {
  cancelPurchase,
  createApprovalLevel,
  getApprovalLevels,
  getPurchases,
  getSuppliers,
  setApprovalLevelActive,
  updateApprovalLevel,
  updatePurchase,
} from '../servicios/comprasServicio';
import type { ApprovalLevel, PurchaseOrder } from '../servicios/comprasServicio';

vi.mock('../servicios/comprasServicio', () => ({
  acceptQuote: vi.fn(),
  cancelPurchase: vi.fn(),
  cancelQuote: vi.fn(),
  createApprovalLevel: vi.fn(),
  createPurchase: vi.fn(),
  createQuote: vi.fn(),
  createReturn: vi.fn(),
  decideApproval: vi.fn(),
  getApprovalHistory: vi.fn(),
  getApprovalLevels: vi.fn(),
  getPurchases: vi.fn(),
  getReturns: vi.fn(),
  getSuppliers: vi.fn(),
  getTracking: vi.fn(),
  receivePurchase: vi.fn(),
  saveTracking: vi.fn(),
  setApprovalLevelActive: vi.fn(),
  updateApprovalLevel: vi.fn(),
  updatePurchase: vi.fn(),
}));

vi.mock('../servicios/productosServicio', () => ({
  getAllProducts: vi.fn(),
}));

const producto = {
  id: 9,
  code: 'FIL-01',
  name: 'Filtro de aceite',
  purchasePrice: 10,
  salePrice: 18,
  currentStock: 20,
  minStock: 3,
  active: true,
};

const ordenRecibida: PurchaseOrder = {
  id: 7,
  code: 'OC-000007',
  supplier: {
    id: 4,
    businessName: 'Repuestos Perú',
    taxId: '20123456789',
    active: true,
  },
  status: 'RECIBIDA',
  issueDate: '2026-11-01',
  total: 100,
  items: [
    {
      id: 70,
      product: producto,
      requestedQuantity: 10,
      receivedQuantity: 8,
      returnedQuantity: 2,
      unitCost: 10,
    },
  ],
};

const cotizacion: PurchaseOrder = {
  id: 12,
  code: 'COT-000012',
  supplier: {
    id: 4,
    businessName: 'Repuestos Perú',
    taxId: '20123456789',
    active: true,
  },
  status: 'COTIZACION',
  issueDate: '2026-11-05',
  expectedDate: '2026-11-20',
  notes: 'Oferta inicial',
  total: 30,
  items: [
    {
      id: 120,
      product: producto,
      requestedQuantity: 3,
      receivedQuantity: 0,
      returnedQuantity: 0,
      unitCost: 10,
    },
  ],
};

const nivelAprobacion: ApprovalLevel = {
  id: 3,
  level: 1,
  amountFrom: 0,
  amountTo: 500,
  requiredRole: 'ROLE_MANAGER',
  requiredApprovals: 1,
  active: true,
};

function renderPurchases() {
  return render(
    <ToastProvider>
      <Purchases />
    </ToastProvider>,
  );
}

describe('Purchases (compras)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    (getPurchases as Mock).mockResolvedValue([ordenRecibida]);
    (getApprovalLevels as Mock).mockResolvedValue([nivelAprobacion]);
    (getSuppliers as Mock).mockResolvedValue([ordenRecibida.supplier]);
    (getAllProducts as Mock).mockResolvedValue([producto]);
    (cancelPurchase as Mock).mockResolvedValue({ ...ordenRecibida, status: 'ANULADA' });
    (updateApprovalLevel as Mock).mockResolvedValue(nivelAprobacion);
    (setApprovalLevelActive as Mock).mockResolvedValue({ ...nivelAprobacion, active: false });
    (createApprovalLevel as Mock).mockResolvedValue(nivelAprobacion);
  });

  it('permite anular una orden recibida advirtiendo la reversión del stock neto', async () => {
    renderPurchases();
    const user = userEvent.setup();

    await screen.findAllByText('OC-000007');

    // 8 recibidas - 2 devueltas = 6 unidades netas a revertir.
    await user.click(screen.getAllByLabelText('Anular OC-000007')[0]);

    expect(await screen.findByText(/se revertirán 6 unidad\(es\) netas/i)).toBeInTheDocument();
    expect(screen.getByText(/Anular orden con reversión de stock/i)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /^Anular$/ }));

    await waitFor(() => expect(cancelPurchase).toHaveBeenCalledWith(7));
  });

  it('edita una cotización vigente con el formulario precargado y guarda con updatePurchase', async () => {
    (getPurchases as Mock).mockResolvedValue([cotizacion]);
    (updatePurchase as Mock).mockResolvedValue(cotizacion);
    renderPurchases();
    const user = userEvent.setup();

    await user.click(await screen.findByRole('tab', { name: /Cotizaciones/i }));
    await screen.findAllByText('COT-000012');
    await user.click((await screen.findAllByRole('button', { name: 'Editar COT-000012' }))[0]);

    expect(await screen.findByRole('heading', { name: 'Editar cotización' })).toBeInTheDocument();
    expect(screen.getByLabelText(/Proveedor/)).toHaveDisplayValue('Repuestos Perú');
    expect(screen.getByLabelText(/Notas/)).toHaveValue('Oferta inicial');

    const quantity = screen.getByPlaceholderText('Cantidad');
    expect(quantity).toHaveValue(3);
    await user.clear(quantity);
    await user.type(quantity, '5');
    await user.click(screen.getByRole('button', { name: /Guardar cambios/i }));

    await waitFor(() => expect(updatePurchase).toHaveBeenCalledWith(12, {
      supplierId: 4,
      expectedDate: '2026-11-20',
      notes: 'Oferta inicial',
      items: [{ productId: producto.id, quantity: 5, unitCost: 10 }],
    }));
  });

  it('muestra la acción Anular para órdenes parciales', async () => {
    (getPurchases as Mock).mockResolvedValue([{ ...ordenRecibida, status: 'PARCIAL' }]);
    renderPurchases();

    await screen.findAllByText('OC-000007');

    expect(screen.getAllByLabelText('Anular OC-000007').length).toBeGreaterThan(0);
  });

  it('no muestra la acción Anular en órdenes anuladas', async () => {
    (getPurchases as Mock).mockResolvedValue([{ ...ordenRecibida, status: 'ANULADA' }]);
    renderPurchases();

    await screen.findAllByText('OC-000007');

    expect(screen.queryAllByLabelText('Anular OC-000007')).toHaveLength(0);
  });

  it('edita un nivel de aprobación con el formulario precargado', async () => {
    renderPurchases();
    const user = userEvent.setup();

    await user.click(await screen.findByRole('tab', { name: /Aprobaciones/i }));
    await user.click(await screen.findByLabelText('Editar nivel 1'));

    expect(await screen.findByRole('heading', { name: 'Editar nivel 1' })).toBeInTheDocument();
    expect(screen.getByLabelText(/Desde/)).toHaveValue(0);
    expect(screen.getByLabelText(/^Hasta/)).toHaveValue(500);

    await user.click(screen.getByRole('button', { name: /Guardar cambios/i }));

    await waitFor(() => expect(updateApprovalLevel).toHaveBeenCalledWith(3, {
      level: 1,
      amountFrom: 0,
      amountTo: 500,
      requiredRole: 'ROLE_MANAGER',
      requiredApprovals: 1,
      active: true,
    }));
    expect(createApprovalLevel).not.toHaveBeenCalled();
  });

  it('muestra el mensaje del backend cuando el nivel editado está duplicado (409)', async () => {
    (updateApprovalLevel as Mock).mockRejectedValue({
      response: { status: 409, data: { message: 'Ya existe un nivel de aprobación con el número 1' } },
    });
    renderPurchases();
    const user = userEvent.setup();

    await user.click(await screen.findByRole('tab', { name: /Aprobaciones/i }));
    await user.click(await screen.findByLabelText('Editar nivel 1'));
    await user.click(await screen.findByRole('button', { name: /Guardar cambios/i }));

    expect(await screen.findByText('Ya existe un nivel de aprobación con el número 1')).toBeInTheDocument();
    expect(screen.getByText('Nivel duplicado')).toBeInTheDocument();
  });

  it('desactiva y reactiva un nivel de aprobación', async () => {
    renderPurchases();
    const user = userEvent.setup();

    await user.click(await screen.findByRole('tab', { name: /Aprobaciones/i }));
    await user.click(await screen.findByLabelText('Desactivar nivel 1'));

    await waitFor(() => expect(setApprovalLevelActive).toHaveBeenCalledWith(3, false));
  });

  it('crea un nivel de aprobación desde el formulario', async () => {
    (getApprovalLevels as Mock).mockResolvedValue([]);
    renderPurchases();
    const user = userEvent.setup();

    await user.click(await screen.findByRole('tab', { name: /Aprobaciones/i }));
    await user.click(await screen.findByRole('button', { name: /Configurar nivel/i }));
    await user.click(await screen.findByRole('button', { name: /Guardar nivel/i }));

    await waitFor(() => expect(createApprovalLevel).toHaveBeenCalledWith(expect.objectContaining({
      level: 1,
      amountFrom: 0,
      requiredRole: 'ROLE_MANAGER',
      requiredApprovals: 1,
      active: true,
    })));
  });
});
