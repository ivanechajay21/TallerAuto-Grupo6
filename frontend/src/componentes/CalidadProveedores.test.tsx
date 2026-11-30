import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import type { Mock } from 'vitest';
import CalidadProveedores from './CalidadProveedores';
import { ToastProvider } from './interfaz/Avisos';
import {
  deleteIncident,
  deleteInspection,
  deletePrice,
  listarEvaluaciones,
  listarIncidencias,
  listarInspecciones,
  listarOfertas,
  listarRecepcionesCompra,
  updateEvaluation,
  updateInspection,
} from '../servicios/abastecimientoServicio';
import type { Supplier } from '../servicios/comprasServicio';
import type { Product } from '../servicios/productosServicio';

const permisos = vi.hoisted(() => ({ actuales: [] as string[] }));

vi.mock('../contexto/ContextoPermisos', () => ({
  usePermissions: () => ({
    permissions: permisos.actuales,
    loading: false,
    hasPermission: (code: string) => permisos.actuales.includes(code),
    hasAny: (codes: string[]) => codes.some((code) => permisos.actuales.includes(code)),
    refresh: async () => {},
  }),
}));

vi.mock('../servicios/abastecimientoServicio', () => ({
  listarIncidencias: vi.fn(),
  crearIncidencia: vi.fn(),
  resolverIncidencia: vi.fn(),
  deleteIncident: vi.fn(),
  listarEvaluaciones: vi.fn(),
  crearEvaluacion: vi.fn(),
  updateEvaluation: vi.fn(),
  deleteEvaluation: vi.fn(),
  listarOfertas: vi.fn(),
  guardarPrecio: vi.fn(),
  deletePrice: vi.fn(),
  listarRecepcionesCompra: vi.fn(),
  listarInspecciones: vi.fn(),
  registrarInspeccion: vi.fn(),
  updateInspection: vi.fn(),
  deleteInspection: vi.fn(),
}));

const suppliers: Supplier[] = [
  { id: 1, businessName: 'Repuestos Andinos', taxId: '20123456789', active: true },
];

const products: Product[] = [
  {
    id: 10,
    code: 'FIL-01',
    name: 'Filtro de aceite',
    purchasePrice: 25,
    salePrice: 40,
    currentStock: 8,
    minStock: 2,
    active: true,
  },
];

function renderizar() {
  return render(
    <ToastProvider>
      <CalidadProveedores
        suppliers={suppliers}
        products={products}
        canViewSuppliers
        canViewProducts
      />
    </ToastProvider>,
  );
}

describe('CalidadProveedores', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    permisos.actuales = ['COMPRAS:VER'];
    (listarIncidencias as Mock).mockResolvedValue([
      {
        id: 1,
        supplier: { id: 1, businessName: 'Repuestos Andinos' },
        category: 'CALIDAD',
        priority: 'ALTA',
        status: 'ABIERTA',
        description: 'Piezas con oxidación',
        reportedAt: '2026-11-20T10:00:00',
      },
    ]);
    (listarEvaluaciones as Mock).mockResolvedValue([]);
    (listarOfertas as Mock).mockResolvedValue([]);
    (listarRecepcionesCompra as Mock).mockResolvedValue([]);
    (listarInspecciones as Mock).mockResolvedValue([]);
  });

  it('muestra las cuatro secciones y las incidencias abiertas', async () => {
    renderizar();

    expect((await screen.findAllByText('Repuestos Andinos')).length).toBeGreaterThan(0);
    expect((await screen.findAllByText('Piezas con oxidación')).length).toBeGreaterThan(0);

    expect(screen.getByRole('tab', { name: /Incidencias/ })).toBeInTheDocument();
    expect(screen.getByRole('tab', { name: /Evaluaciones/ })).toBeInTheDocument();
    expect(screen.getByRole('tab', { name: /Precios y ofertas/ })).toBeInTheDocument();
    expect(screen.getByRole('tab', { name: /Inspecciones/ })).toBeInTheDocument();
  });

  it('permite navegar entre las secciones de calidad', async () => {
    const user = userEvent.setup();
    renderizar();

    await screen.findAllByText('Piezas con oxidación');

    await user.click(screen.getByRole('tab', { name: /Evaluaciones/ }));
    expect(
      screen.getByText('Evaluaciones de calidad, entrega y servicio con puntajes de 1 a 5.'),
    ).toBeInTheDocument();

    await user.click(screen.getByRole('tab', { name: /Precios y ofertas/ }));
    expect(screen.getByText('Proveedor')).toBeInTheDocument();
    expect(screen.getByText('Producto')).toBeInTheDocument();

    await user.click(screen.getByRole('tab', { name: /Inspecciones/ }));
    expect(screen.getByText('Recepción de compra')).toBeInTheDocument();
  });

  it('oculta los botones de escritura si solo tiene COMPRAS:VER', async () => {
    renderizar();

    await screen.findAllByText('Piezas con oxidación');

    expect(screen.queryByRole('button', { name: /Nueva incidencia/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Resolver/i })).not.toBeInTheDocument();
    expect(screen.getByText(/Modo solo lectura/)).toBeInTheDocument();

    await userEvent.setup().click(screen.getByRole('tab', { name: /Evaluaciones/ }));
    expect(screen.queryByRole('button', { name: /Nueva evaluación/i })).not.toBeInTheDocument();

    await userEvent.setup().click(screen.getByRole('tab', { name: /Precios y ofertas/ }));
    expect(screen.queryByRole('button', { name: /Registrar precio/i })).not.toBeInTheDocument();
  });

  it('muestra los accesos de escritura cuando el rol tiene los permisos', async () => {
    permisos.actuales = ['COMPRAS:VER', 'COMPRAS:EDITAR', 'COMPRAS:APROBAR', 'COMPRAS:RECEPCIONAR'];
    renderizar();

    await screen.findAllByText('Piezas con oxidación');
    expect(screen.getByRole('button', { name: /Nueva incidencia/i })).toBeInTheDocument();
    expect(screen.getAllByRole('button', { name: /Resolver/i }).length).toBeGreaterThan(0);

    const user = userEvent.setup();
    await user.click(screen.getByRole('tab', { name: /Evaluaciones/ }));
    expect(screen.getByRole('button', { name: /Nueva evaluación/i })).toBeInTheDocument();

    await user.click(screen.getByRole('tab', { name: /Precios y ofertas/ }));
    expect(screen.getByRole('button', { name: /Registrar precio/i })).toBeInTheDocument();
  });

  it('bloquea la pestaña completa cuando falta COMPRAS:VER', () => {
    permisos.actuales = [];
    renderizar();

    expect(screen.getByText('Sin acceso a calidad de proveedores')).toBeInTheDocument();
    expect(screen.queryByRole('tab', { name: /Incidencias/ })).not.toBeInTheDocument();
    expect(listarIncidencias).not.toHaveBeenCalled();
  });

  it('elimina una incidencia tras confirmar el diálogo', async () => {
    permisos.actuales = ['COMPRAS:VER', 'COMPRAS:EDITAR'];
    (deleteIncident as Mock).mockResolvedValue(undefined);
    const user = userEvent.setup();
    renderizar();

    await screen.findAllByText('Piezas con oxidación');
    await user.click(screen.getAllByRole('button', { name: /Eliminar/i })[0]);

    const dialogo = screen.getByRole('alertdialog');
    expect(within(dialogo).getByText('Eliminar incidencia')).toBeInTheDocument();

    await user.click(within(dialogo).getByRole('button', { name: 'Eliminar' }));

    await waitFor(() => expect(deleteIncident).toHaveBeenCalledWith(1));
  });

  it('edita una evaluación con el formulario precargado', async () => {
    permisos.actuales = ['COMPRAS:VER', 'COMPRAS:APROBAR'];
    (listarEvaluaciones as Mock).mockResolvedValue([
      {
        id: 3,
        supplier: { id: 1, businessName: 'Repuestos Andinos' },
        evaluationDate: '2026-11-10',
        qualityScore: 3,
        deliveryScore: 4,
        serviceScore: 5,
        notes: 'Entrega puntual',
      },
    ]);
    (updateEvaluation as Mock).mockResolvedValue({});
    const user = userEvent.setup();
    renderizar();

    await user.click(screen.getByRole('tab', { name: /Evaluaciones/ }));
    await screen.findAllByText('3 / 5');
    await user.click(screen.getAllByRole('button', { name: /Editar/i })[0]);

    expect(screen.getByText('Editar evaluación de proveedor')).toBeInTheDocument();

    await user.selectOptions(screen.getByLabelText(/Calidad/), '2');
    await user.click(screen.getByRole('button', { name: /Guardar cambios/i }));

    await waitFor(() =>
      expect(updateEvaluation).toHaveBeenCalledWith(
        1,
        3,
        expect.objectContaining({
          evaluationDate: '2026-11-10',
          qualityScore: 2,
          deliveryScore: 4,
          serviceScore: 5,
          notes: 'Entrega puntual',
        }),
      ),
    );
  });

  it('da de baja un precio del listado de ofertas', async () => {
    permisos.actuales = ['COMPRAS:VER', 'COMPRAS:APROBAR'];
    (listarOfertas as Mock).mockResolvedValue([
      {
        id: 9,
        supplier: { id: 1, businessName: 'Repuestos Andinos' },
        product: { id: 10, code: 'FIL-01', name: 'Filtro de aceite' },
        unitPrice: 45,
        minimumQuantity: 1,
        leadTimeDays: 2,
        validFrom: '2026-11-01',
        validUntil: null,
        active: true,
      },
    ]);
    (deletePrice as Mock).mockResolvedValue(undefined);
    const user = userEvent.setup();
    renderizar();

    await user.click(screen.getByRole('tab', { name: /Precios y ofertas/ }));
    await screen.findAllByText('Activo');
    await user.click(screen.getAllByRole('button', { name: /Eliminar/i })[0]);

    const dialogo = screen.getByRole('alertdialog');
    expect(within(dialogo).getByText('Dar de baja el precio')).toBeInTheDocument();
    await user.click(within(dialogo).getByRole('button', { name: 'Dar de baja' }));

    await waitFor(() => expect(deletePrice).toHaveBeenCalledWith(1, 10));
  });

  it('edita y elimina una inspección de la recepción seleccionada', async () => {
    permisos.actuales = ['COMPRAS:VER', 'COMPRAS:RECEPCIONAR'];
    const producto = { id: 10, code: 'FIL-01', name: 'Filtro de aceite' };
    (listarRecepcionesCompra as Mock).mockResolvedValue([
      {
        id: 5,
        receiptNumber: 'RC-1',
        receivedAt: '2026-11-01T10:00:00',
        orderId: 1,
        orderCode: 'OC-1',
        items: [{ id: 1, product: producto, quantity: 10, unitCost: 25 }],
      },
    ]);
    (listarInspecciones as Mock).mockResolvedValue([
      {
        id: 7,
        receipt: {
          id: 5,
          receiptNumber: 'RC-1',
          receivedAt: '2026-11-01T10:00:00',
        },
        product: producto,
        result: 'OBSERVADA',
        acceptedQuantity: 8,
        rejectedQuantity: 1,
        inspectedAt: '2026-11-02T09:00:00',
        observations: 'Rayado',
      },
    ]);
    (updateInspection as Mock).mockResolvedValue({});
    (deleteInspection as Mock).mockResolvedValue(undefined);
    const user = userEvent.setup();
    renderizar();

    await user.click(screen.getByRole('tab', { name: /Inspecciones/ }));
    await screen.findAllByText('Rayado');
    await user.click(screen.getAllByRole('button', { name: /Editar/i })[0]);

    expect(screen.getByText('Editar inspección de recepción')).toBeInTheDocument();
    expect(screen.getByDisplayValue('Filtro de aceite · FIL-01')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Guardar cambios/i }));
    await waitFor(() =>
      expect(updateInspection).toHaveBeenCalledWith(
        5,
        7,
        expect.objectContaining({
          result: 'OBSERVADA',
          acceptedQuantity: 8,
          rejectedQuantity: 1,
          observations: 'Rayado',
        }),
      ),
    );

    await user.click(screen.getAllByRole('button', { name: /Eliminar/i })[0]);
    const dialogo = screen.getByRole('alertdialog');
    await user.click(within(dialogo).getByRole('button', { name: 'Eliminar' }));

    await waitFor(() => expect(deleteInspection).toHaveBeenCalledWith(5, 7));
  });
});
