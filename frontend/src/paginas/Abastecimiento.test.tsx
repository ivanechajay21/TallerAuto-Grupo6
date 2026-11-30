import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import type { Mock } from 'vitest';
import Supply from './Abastecimiento';
import { ToastProvider } from '../componentes/interfaz/Avisos';
import { getAllProducts } from '../servicios/productosServicio';
import {
  getBudget,
  getForecasts,
  getPayables,
  getPlans,
  getPolicies,
  getPurchaseRequests,
  getPurchases,
  getReplenishmentSuggestions,
  getSuppliers,
  getSupplyDashboard,
} from '../servicios/comprasServicio';
import { deleteForecast, setPolicyActive, updatePayable, updatePurchaseRequest } from '../servicios/abastecimientoAdminServicio';

vi.mock('../servicios/comprasServicio', () => ({
  cancelPayable: vi.fn(),
  changePurchaseRequestStatus: vi.fn(),
  convertPlan: vi.fn(),
  convertPurchaseRequest: vi.fn(),
  createPayable: vi.fn(),
  createPlan: vi.fn(),
  createPurchaseRequest: vi.fn(),
  deactivateBudget: vi.fn(),
  deletePlan: vi.fn(),
  generatePlan: vi.fn(),
  getBudget: vi.fn(),
  getForecasts: vi.fn(),
  getPayables: vi.fn(),
  getPolicies: vi.fn(),
  getPlans: vi.fn(),
  getPurchaseRequestHistory: vi.fn(),
  getPurchaseRequests: vi.fn(),
  getPurchases: vi.fn(),
  getReplenishmentSuggestions: vi.fn(),
  getSuppliers: vi.fn(),
  getSupplyDashboard: vi.fn(),
  payPayable: vi.fn(),
  saveBudget: vi.fn(),
  saveForecast: vi.fn(),
  savePolicy: vi.fn(),
  updatePlan: vi.fn(),
}));

vi.mock('../servicios/productosServicio', () => ({
  getAllProducts: vi.fn(),
}));

vi.mock('../servicios/abastecimientoAdminServicio', () => ({
  deleteForecast: vi.fn(),
  setPolicyActive: vi.fn(),
  updatePayable: vi.fn(),
  updatePurchaseRequest: vi.fn(),
}));

const producto = {
  id: 1,
  code: 'FIL-01',
  name: 'Filtro de aire',
  purchasePrice: 10,
  salePrice: 18,
  currentStock: 2,
  minStock: 5,
  active: true,
};

const productoAceite = {
  id: 2,
  code: 'ACE-02',
  name: 'Aceite 5W-30',
  purchasePrice: 20,
  salePrice: 35,
  currentStock: 1,
  minStock: 3,
  active: true,
};

const proveedor = { id: 4, businessName: 'Repuestos Perú', taxId: '20123456789', active: true };

const sugerencias = [
  {
    productId: producto.id,
    code: producto.code,
    name: producto.name,
    currentStock: producto.currentStock,
    minStock: producto.minStock,
    suggestedQuantity: 8,
    policyApplied: true,
    reorderPoint: 6,
    minimumLot: 2,
    targetStock: 20,
    leadTimeDays: 5,
    preferredSupplierId: proveedor.id,
    preferredSupplier: proveedor.businessName,
  },
  {
    productId: productoAceite.id,
    code: productoAceite.code,
    name: productoAceite.name,
    currentStock: productoAceite.currentStock,
    minStock: productoAceite.minStock,
    suggestedQuantity: 4,
    policyApplied: false,
  },
];

const politica = {
  id: 11,
  product: producto,
  preferredSupplier: proveedor,
  reorderPoint: 6,
  minimumLot: 2,
  targetStock: 20,
  leadTimeDays: 5,
  active: true,
};

const pronostico = {
  id: 21,
  period: '2026-11',
  product: productoAceite,
  forecastQuantity: 12,
  safetyStock: 3,
  registeredAt: '2026-11-01T10:00:00',
  notes: 'Campaña de fin de año',
};

const solicitudPendiente = {
  id: 31,
  code: 'SC-0001',
  requestedAt: '2026-11-20T10:00:00',
  status: 'PENDIENTE',
  notes: 'Reposición de filtros',
  items: [{ id: 301, product: producto, quantity: 3 }],
};

const facturaPendiente = {
  id: 41,
  number: 'F001-1',
  issueDate: '2026-11-01',
  dueDate: '2026-11-30',
  total: 120,
  balance: 120,
  status: 'PENDIENTE',
  purchaseOrder: { id: 9, code: 'OC-000009', status: 'RECIBIDA', supplierName: proveedor.businessName },
  payments: [] as Array<{ id: number; amount: number; method: string; paidAt: string; reference?: string }>,
};

function renderSupply() {
  return render(
    <ToastProvider>
      <Supply />
    </ToastProvider>
  );
}

describe('Abastecimiento (reposición y pronósticos)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    (getSupplyDashboard as Mock).mockResolvedValue({
      criticalProducts: 1,
      pendingRequests: 0,
      pendingOrders: 0,
      delayedShipments: 0,
      openDebt: 0,
      topSuppliers: [],
      actions: [],
    });
    (getReplenishmentSuggestions as Mock).mockResolvedValue(sugerencias);
    (getPolicies as Mock).mockResolvedValue([politica]);
    (getPlans as Mock).mockResolvedValue([]);
    (getPurchaseRequests as Mock).mockResolvedValue([]);
    (getPurchases as Mock).mockResolvedValue([]);
    (getPayables as Mock).mockResolvedValue([]);
    (getBudget as Mock).mockResolvedValue({
      period: '2026-11',
      limitAmount: 1000,
      committedAmount: 0,
      availableAmount: 1000,
      percentageUsed: 0,
      alertPercentage: 80,
      status: 'DISPONIBLE',
      active: true,
    });
    (getForecasts as Mock).mockResolvedValue([pronostico]);
    (getSuppliers as Mock).mockResolvedValue([proveedor]);
    (getAllProducts as Mock).mockResolvedValue([producto, productoAceite]);
    (setPolicyActive as Mock).mockResolvedValue({ id: politica.id, active: false });
    (deleteForecast as Mock).mockResolvedValue(undefined);
  });

  it('edita la política precargada de una fila de reposición', async () => {
    renderSupply();
    const user = userEvent.setup();

    await user.click(await screen.findByRole('tab', { name: /Reposición/ }));
    await screen.findAllByText('Filtro de aire');

    const editButtons = await screen.findAllByRole('button', { name: 'Editar' });
    expect(editButtons.length).toBeGreaterThan(0);
    await user.click(editButtons[0]);

    expect(await screen.findByRole('heading', { name: 'Editar política de reposición' })).toBeInTheDocument();
    expect(screen.getByLabelText(/^Producto/)).toHaveDisplayValue('Filtro de aire');
    expect(screen.getByLabelText(/Proveedor preferido/)).toHaveDisplayValue('Repuestos Perú');
    expect(screen.getByLabelText(/Punto de reorden/)).toHaveValue(6);
    expect(screen.getByLabelText(/Lote mínimo/)).toHaveValue(2);
    expect(screen.getByLabelText(/Existencias objetivo/)).toHaveValue(20);
    expect(screen.getByLabelText(/Plazo \(días\)/)).toHaveValue(5);
  });

  it('elimina una política con confirmación y recarga la reposición', async () => {
    renderSupply();
    const user = userEvent.setup();

    await user.click(await screen.findByRole('tab', { name: /Reposición/ }));
    await screen.findAllByText('Filtro de aire');

    const deleteButtons = await screen.findAllByRole('button', { name: 'Eliminar' });
    expect(deleteButtons.length).toBeGreaterThan(0);
    await user.click(deleteButtons[0]);

    expect(await screen.findByText('Eliminar política de reposición')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Eliminar política' }));

    await waitFor(() => expect(setPolicyActive).toHaveBeenCalledWith(politica.id, false));
  });

  it('elimina un pronóstico del período con confirmación', async () => {
    renderSupply();
    const user = userEvent.setup();

    await user.click(await screen.findByRole('tab', { name: /Pronósticos/ }));
    await screen.findAllByText('Aceite 5W-30');

    const deleteButtons = await screen.findAllByRole('button', { name: 'Eliminar' });
    expect(deleteButtons.length).toBeGreaterThan(0);
    await user.click(deleteButtons[0]);

    expect(await screen.findByText('Eliminar pronóstico de demanda')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Eliminar pronóstico' }));

    await waitFor(() => expect(deleteForecast).toHaveBeenCalledWith(pronostico.id));
  });

  it('edita una solicitud pendiente con sus líneas precargadas', async () => {
    (getPurchaseRequests as Mock).mockResolvedValue([solicitudPendiente]);
    renderSupply();
    const user = userEvent.setup();

    await user.click(await screen.findByRole('tab', { name: /Solicitudes/ }));
    await screen.findAllByText('SC-0001');
    const editButtons = await screen.findAllByRole('button', { name: 'Editar' });
    await user.click(editButtons[0]);

    expect(await screen.findByRole('heading', { name: 'Editar SC-0001' })).toBeInTheDocument();
    expect(screen.getByLabelText(/^Notas/)).toHaveValue('Reposición de filtros');
    const quantity = screen.getByLabelText('Cantidad de la línea 1');
    expect(quantity).toHaveValue(3);

    await user.clear(quantity);
    await user.type(quantity, '5');
    await user.click(screen.getByRole('button', { name: 'Guardar cambios' }));

    await waitFor(() => expect(updatePurchaseRequest).toHaveBeenCalledWith(31, {
      notes: 'Reposición de filtros',
      items: [{ productId: producto.id, quantity: 5 }],
    }));
  });

  it('edita una cuenta por pagar pendiente sin pagos', async () => {
    (getPayables as Mock).mockResolvedValue([facturaPendiente]);
    renderSupply();
    const user = userEvent.setup();

    await user.click(await screen.findByRole('tab', { name: /Cuentas por pagar/ }));
    await screen.findAllByText('F001-1');
    const editButtons = await screen.findAllByRole('button', { name: 'Editar' });
    await user.click(editButtons[0]);

    expect(await screen.findByRole('heading', { name: 'Editar F001-1' })).toBeInTheDocument();
    expect(screen.getByLabelText(/Número de factura/)).toHaveValue('F001-1');
    expect(screen.getByLabelText(/Total \(S\/\)/)).toHaveValue(120);

    const total = screen.getByLabelText(/Total \(S\/\)/);
    await user.clear(total);
    await user.type(total, '150');
    await user.click(screen.getByRole('button', { name: 'Guardar cambios' }));

    await waitFor(() => expect(updatePayable).toHaveBeenCalledWith(41, {
      number: 'F001-1',
      issueDate: '2026-11-01',
      dueDate: '2026-11-30',
      total: 150,
    }));
  });

  it('edita una cuenta por pagar parcial con pagos y avisa el mínimo permitido', async () => {
    (getPayables as Mock).mockResolvedValue([{
      ...facturaPendiente,
      status: 'PARCIAL',
      balance: 100,
      payments: [{ id: 7, amount: 20, method: 'CASH', paidAt: '2026-11-10T09:00:00' }],
    }]);
    renderSupply();
    const user = userEvent.setup();

    await user.click(await screen.findByRole('tab', { name: /Cuentas por pagar/ }));
    await screen.findAllByText('F001-1');
    const editButtons = await screen.findAllByRole('button', { name: 'Editar' });
    await user.click(editButtons[0]);

    expect(await screen.findByRole('heading', { name: 'Editar F001-1' })).toBeInTheDocument();
    expect(screen.getByLabelText(/Número de factura/)).toHaveValue('F001-1');
    expect(screen.getByLabelText(/Total \(S\/\)/)).toHaveValue(120);
    expect(screen.getByText(/no menor a lo pagado/)).toBeInTheDocument();

    const total = screen.getByLabelText(/Total \(S\/\)/);
    await user.clear(total);
    await user.type(total, '90');
    await user.click(screen.getByRole('button', { name: 'Guardar cambios' }));

    await waitFor(() => expect(updatePayable).toHaveBeenCalledWith(41, {
      number: 'F001-1',
      issueDate: '2026-11-01',
      dueDate: '2026-11-30',
      total: 90,
    }));
  });

  it('bloquea guardar una cuenta por pagar con total menor a lo pagado', async () => {
    (getPayables as Mock).mockResolvedValue([{
      ...facturaPendiente,
      status: 'PARCIAL',
      balance: 60,
      payments: [{ id: 7, amount: 60, method: 'CASH', paidAt: '2026-11-10T09:00:00' }],
    }]);
    renderSupply();
    const user = userEvent.setup();

    await user.click(await screen.findByRole('tab', { name: /Cuentas por pagar/ }));
    await screen.findAllByText('F001-1');
    const editButtons = await screen.findAllByRole('button', { name: 'Editar' });
    await user.click(editButtons[0]);

    const total = await screen.findByLabelText(/Total \(S\/\)/);
    await user.clear(total);
    await user.type(total, '50');
    await user.click(screen.getByRole('button', { name: 'Guardar cambios' }));

    expect((await screen.findAllByText(/no puede ser menor a lo pagado/)).length).toBeGreaterThan(0);
    expect(updatePayable).not.toHaveBeenCalled();
  });

  it('oculta Editar en cuentas por pagar pagadas o anuladas', async () => {
    (getPayables as Mock).mockResolvedValue([
      { ...facturaPendiente, id: 51, number: 'F001-51', status: 'PAGADA', balance: 0 },
      { ...facturaPendiente, id: 52, number: 'F001-52', status: 'ANULADA' },
    ]);
    renderSupply();
    const user = userEvent.setup();

    await user.click(await screen.findByRole('tab', { name: /Cuentas por pagar/ }));
    await screen.findAllByText('F001-51');

    expect(screen.queryByRole('button', { name: 'Editar' })).not.toBeInTheDocument();
  });
});
