import { LayoutGrid, List } from 'lucide-react';
import { cn } from '../../lib/utilidades';

export type ModoVista = 'tabla' | 'tarjetas';

interface SelectorVistaProps {
  vista: ModoVista;
  onChange: (vista: ModoVista) => void;
  className?: string;
}

/**
 * Selector compacto para alternar entre la vista de tabla y la de tarjetas.
 *
 * <p>Se usa en los módulos con listados para conservar una sola fuente de datos y
 * permitir que el usuario elija la densidad visual que prefiera.</p>
 */
export default function SelectorVista({ vista, onChange, className }: SelectorVistaProps) {
  const base = 'rounded-lg p-1.5 transition';
  const activo =
    'bg-blue-600 text-white shadow-sm shadow-blue-600/20 dark:bg-blue-500 dark:text-white';
  const inactivo = 'text-slate-400 hover:text-slate-700 dark:hover:text-slate-200';

  return (
    <div
      className={cn(
        'ml-auto flex rounded-xl border border-slate-200 p-0.5 dark:border-slate-700',
        className
      )}
    >
      <button
        type="button"
        onClick={() => onChange('tabla')}
        className={cn(base, vista === 'tabla' ? activo : inactivo)}
        title="Vista de tabla"
        aria-label="Vista de tabla"
        aria-pressed={vista === 'tabla'}
      >
        <List size={16} />
      </button>
      <button
        type="button"
        onClick={() => onChange('tarjetas')}
        className={cn(base, vista === 'tarjetas' ? activo : inactivo)}
        title="Vista de tarjetas"
        aria-label="Vista de tarjetas"
        aria-pressed={vista === 'tarjetas'}
      >
        <LayoutGrid size={16} />
      </button>
    </div>
  );
}
