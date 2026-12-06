import { CheckCircle2, X } from 'lucide-react';
import { cn } from '../../lib/utilidades';
import { evaluarContrasena } from '../../lib/contrasena';

interface IndicadorContrasenaProps {
  password: string;
  confirmPassword?: string;
  id?: string;
  className?: string;
}

/**
 * Barra de progreso y lista de requisitos de una contraseña nueva.
 * Valida longitud, mayúscula, minúscula, número y símbolo.
 */
export default function IndicadorContrasena({
  password,
  confirmPassword,
  id = 'password-requirements',
  className,
}: IndicadorContrasenaProps) {
  const { checks, score, total, valid } = evaluarContrasena(password);
  const requisitos = [
    ['length', '12 a 72 caracteres'],
    ['upper', 'Una mayúscula'],
    ['lower', 'Una minúscula'],
    ['number', 'Un número'],
    ['symbol', 'Un símbolo'],
  ] as const;
  const colorBarra =
    score === total
      ? 'bg-emerald-500'
      : score >= 4
        ? 'bg-blue-500'
        : score >= 3
          ? 'bg-amber-500'
          : 'bg-red-500';
  const noCoinciden = Boolean(password && confirmPassword && password !== confirmPassword);

  return (
    <div
      className={cn(
        'rounded-xl border border-slate-200 bg-slate-50/60 p-3.5 dark:border-slate-700 dark:bg-slate-800/30',
        className,
      )}
    >
      <div className="flex items-center justify-between gap-3">
        <p className="text-xs font-bold uppercase tracking-wide text-slate-500 dark:text-slate-400">
          Seguridad de la contraseña
        </p>
        <span
          className={cn(
            'text-[11px] font-semibold tabular-nums',
            valid ? 'text-emerald-600 dark:text-emerald-400' : 'text-slate-400',
          )}
          aria-live="polite"
        >
          {score}/{total}
        </span>
      </div>
      <div className="mt-2 h-1.5 overflow-hidden rounded-full bg-slate-200 dark:bg-slate-700">
        <div
          className={cn('h-full rounded-full transition-all duration-300', colorBarra)}
          style={{ width: `${(score / total) * 100}%` }}
        />
      </div>
      <div
        id={id}
        className="mt-2 grid grid-cols-1 gap-1.5 text-[11px] text-slate-500 dark:text-slate-400 sm:grid-cols-2"
      >
        {requisitos.map(([key, label]) => {
          const ok = checks[key];
          return (
            <span
              key={key}
              className={cn('flex items-center gap-1', ok && 'text-emerald-600 dark:text-emerald-400')}
            >
              {ok ? <CheckCircle2 size={12} /> : <X size={12} />}
              {label}
            </span>
          );
        })}
      </div>
      {noCoinciden && (
        <p className="mt-2 text-[11px] font-medium text-red-600 dark:text-red-400" role="alert">
          Las contraseñas no coinciden.
        </p>
      )}
    </div>
  );
}
