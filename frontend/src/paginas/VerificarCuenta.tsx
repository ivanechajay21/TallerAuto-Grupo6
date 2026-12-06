import { useEffect, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { CheckCircle2, Mail, Wrench, X } from 'lucide-react';
import { verificarCuenta } from '../servicios/autenticacionServicio';
import ThemeToggle from '../componentes/BotonTema';

type Estado = 'cargando' | 'ok' | 'error' | 'sin-token';

/**
 * Página pública que consume el enlace de verificación enviado por correo.
 * Confirma el correo y deja la cuenta pendiente de aprobación por un administrador.
 */
export default function VerificarCuenta() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token')?.trim() ?? '';
  const [estado, setEstado] = useState<Estado>(token ? 'cargando' : 'sin-token');
  const [mensaje, setMensaje] = useState('');
  const solicitado = useRef(false);

  useEffect(() => {
    if (!token || solicitado.current) return;
    solicitado.current = true;

    verificarCuenta(token)
      .then((respuesta) => {
        setMensaje(respuesta.message);
        setEstado('ok');
      })
      .catch((error) => {
        const detalle =
          (error as { response?: { data?: { message?: string } } })?.response?.data?.message
          || 'No se pudo verificar la cuenta. El enlace pudo expirar.';
        setMensaje(detalle);
        setEstado('error');
      });
  }, [token]);

  return (
    <div className="relative flex min-h-dvh items-center justify-center overflow-hidden bg-gradient-to-br from-slate-50 via-blue-50 to-blue-50 p-4 text-slate-900 dark:from-slate-950 dark:via-[#070e24] dark:to-[#040817] dark:text-slate-100">
      <div className="pointer-events-none absolute -left-32 -top-32 h-96 w-96 rounded-full bg-blue-500/20 blur-3xl" />
      <div className="absolute right-4 top-4 sm:right-6 sm:top-6">
        <ThemeToggle className="border-slate-200 bg-white text-slate-600 hover:border-slate-300 hover:bg-slate-50 hover:text-slate-900 dark:border-white/20 dark:bg-slate-800/70 dark:text-white dark:hover:border-white/40" />
      </div>

      <div className="relative w-full max-w-md animate-slide-up">
        <div className="mb-8 flex flex-col items-center text-center">
          <div className="flex h-14 w-14 items-center justify-center rounded-2xl bg-blue-600 text-white shadow-lg shadow-blue-600/25 ring-1 ring-blue-400/20">
            <Wrench size={26} />
          </div>
          <h1 className="mt-4 text-2xl font-bold text-slate-900 dark:text-white">SIGTM</h1>
          <p className="text-sm text-slate-500 dark:text-blue-200">Verificación de cuenta</p>
        </div>

        <div className="rounded-3xl border border-white/10 bg-white p-6 text-center shadow-2xl sm:p-8 dark:border-slate-800 dark:bg-slate-900">
          {estado === 'cargando' && (
            <div className="animate-fade-in">
              <div className="mx-auto mb-4 flex h-16 w-16 items-center justify-center rounded-full bg-blue-50 text-blue-600 dark:bg-blue-500/15 dark:text-blue-400">
                <Mail size={30} />
              </div>
              <h2 className="text-lg font-bold text-slate-900 dark:text-white">
                Verificando tu cuenta
              </h2>
              <p className="mt-2 text-sm text-slate-500 dark:text-slate-400">
                Estamos confirmando tu correo. Esto tomará solo un momento.
              </p>
              <div className="mx-auto mt-6 h-1 w-40 overflow-hidden rounded-full bg-slate-100 dark:bg-slate-800">
                <div className="h-full w-1/2 animate-pulse rounded-full bg-blue-500" />
              </div>
            </div>
          )}

          {estado === 'ok' && (
            <div className="animate-fade-in">
              <div className="mx-auto mb-4 flex h-16 w-16 items-center justify-center rounded-full bg-emerald-50 text-emerald-600 dark:bg-emerald-500/15 dark:text-emerald-400">
                <CheckCircle2 size={32} />
              </div>
              <h2 className="text-lg font-bold text-slate-900 dark:text-white">
                Correo verificado
              </h2>
              <p className="mt-2 text-sm leading-relaxed text-slate-500 dark:text-slate-400">
                {mensaje || 'Tu correo fue confirmado. Tu cuenta queda pendiente de aprobación por un administrador.'}
              </p>
              <div className="mt-6">
                <Link
                  to="/acceso"
                  className="inline-flex items-center gap-2 rounded-xl bg-blue-600 px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-blue-500"
                >
                  Volver al inicio de sesión
                </Link>
              </div>
            </div>
          )}

          {(estado === 'error' || estado === 'sin-token') && (
            <div className="animate-fade-in">
              <div className="mx-auto mb-4 flex h-16 w-16 items-center justify-center rounded-full bg-red-50 text-red-600 dark:bg-red-500/15 dark:text-red-400">
                <X size={30} />
              </div>
              <h2 className="text-lg font-bold text-slate-900 dark:text-white">
                No pudimos verificar la cuenta
              </h2>
              <p className="mt-2 text-sm leading-relaxed text-slate-500 dark:text-slate-400">
                {estado === 'sin-token'
                  ? 'El enlace está incompleto. Abre nuevamente el enlace que recibiste por correo.'
                  : mensaje}
              </p>
              <p className="mt-4 text-xs text-slate-400 dark:text-slate-500">
                Si el enlace expiró, pide a un administrador que active tu cuenta o que reenvíe la
                verificación.
              </p>
              <div className="mt-6 flex flex-col gap-2">
                <Link
                  to="/acceso"
                  className="inline-flex items-center justify-center gap-2 rounded-xl bg-blue-600 px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-blue-500"
                >
                  Volver al inicio de sesión
                </Link>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
