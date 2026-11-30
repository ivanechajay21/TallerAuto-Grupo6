import { useState } from 'react';
import { Link } from 'react-router-dom';
import { forgotPassword } from '../servicios/autenticacionServicio';
import { Mail, Wrench, ArrowLeft, CheckCircle2, ShieldCheck, AlertCircle } from 'lucide-react';
import { CampoFormulario, estiloCampo } from '../componentes/interfaz/Formulario';
import ThemeToggle from '../componentes/BotonTema';

export default function ForgotPassword() {
  const [email, setEmail] = useState('');
  const [loading, setLoading] = useState(false);
  const [sent, setSent] = useState(false);
  const [error, setError] = useState('');

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      await forgotPassword(email.trim());
      setSent(true);
    } catch {
      setError('No se pudo procesar la solicitud. Inténtalo de nuevo.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="relative flex min-h-dvh items-center justify-center overflow-hidden bg-gradient-to-br from-slate-50 via-blue-50 to-blue-50 p-4 text-slate-900 dark:from-slate-950 dark:via-[#070e24] dark:to-[#040817] dark:text-slate-100">
      <div className="pointer-events-none absolute -left-32 -top-32 h-96 w-96 rounded-full bg-blue-500/20 blur-3xl" />
      <div className="absolute right-4 top-4 sm:right-6 sm:top-6">
        <ThemeToggle className="border-slate-200 bg-white text-slate-600 hover:border-slate-300 hover:bg-slate-50 hover:text-slate-900 dark:border-white/20 dark:bg-slate-800/70 dark:text-white dark:hover:border-white/40" />
      </div>

      <div className="relative w-full max-w-md animate-slide-up">
        <div className="mb-8 flex flex-col items-center text-center">
          <div className="flex h-14 w-14 items-center justify-center rounded-2xl bg-blue-600 text-white shadow-lg shadow-blue-600/25 ring-1 ring-blue-400/20">
            <Wrench size={26} aria-hidden="true" />
          </div>
          <h1 className="mt-4 text-2xl font-bold text-slate-900 dark:text-white">SIGTM</h1>
          <p className="text-sm text-slate-500 dark:text-blue-200">Recupera el acceso a tu cuenta</p>
        </div>

        <div className="rounded-3xl border border-white/10 bg-white p-6 shadow-2xl sm:p-8 dark:border-slate-800 dark:bg-slate-900">
          {sent ? (
            <div className="text-center animate-fade-in">
              <div className="mx-auto mb-4 flex h-16 w-16 items-center justify-center rounded-full bg-emerald-50 text-emerald-600 dark:bg-emerald-500/15 dark:text-emerald-400">
                <CheckCircle2 size={32} aria-hidden="true" />
              </div>
              <h2 className="text-lg font-bold text-slate-900 dark:text-white">Revisa tu correo</h2>
              <p className="mt-2 text-sm leading-relaxed text-slate-500 dark:text-slate-400">
                Si <span className="font-semibold text-slate-700 dark:text-slate-200">{email}</span> está registrado,
                te enviamos un enlace para restablecer tu contraseña. El enlace es válido por 30 minutos.
              </p>
              <p className="mt-4 flex items-center justify-center gap-1.5 text-xs text-slate-400 dark:text-slate-500">
                <ShieldCheck size={14} aria-hidden="true" /> Revisa también la carpeta de spam.
              </p>
              <div className="mt-6">
                <Link
                  to="/acceso"
                  className="inline-flex items-center gap-2 rounded-xl bg-blue-600 px-5 py-3 text-sm font-semibold text-white transition hover:bg-blue-500"
                >
                  <ArrowLeft size={16} aria-hidden="true" /> Volver al inicio de sesión
                </Link>
              </div>
            </div>
          ) : (
            <>
              <h2 className="text-lg font-bold text-slate-900 dark:text-white">¿Olvidaste tu contraseña?</h2>
              <p className="mt-1 mb-6 text-sm text-slate-500 dark:text-slate-400">
                Ingresa el correo de tu cuenta y te enviaremos las instrucciones.
              </p>
              <form onSubmit={handleSubmit} className="space-y-4">
                <CampoFormulario label="Correo electrónico" required>
                  <div className="relative">
                    <Mail
                      size={18}
                      aria-hidden="true"
                      className="pointer-events-none absolute inset-y-0 left-3.5 my-auto text-slate-400 dark:text-slate-500"
                    />
                    <input
                      id="email"
                      name="email"
                      type="email"
                      required
                      value={email}
                      onChange={(e) => setEmail(e.target.value)}
                      className={`${estiloCampo} pl-11`}
                      placeholder="tu@correo.com"
                      autoComplete="email"
                      maxLength={150}
                      aria-invalid={error ? true : undefined}
                      aria-describedby={
                        error ? 'recuperar-email-hint recuperar-error' : 'recuperar-email-hint'
                      }
                    />
                  </div>
                </CampoFormulario>
                <p
                  id="recuperar-email-hint"
                  className="text-xs leading-relaxed text-slate-400 dark:text-slate-500"
                >
                  Usa el correo real registrado en tu cuenta. Si es una cuenta Gmail, revisa también la carpeta de spam.
                </p>

                {error && (
                  <p
                    id="recuperar-error"
                    role="alert"
                    className="flex items-start gap-2 rounded-xl border border-red-200 bg-red-50 p-3 text-xs font-medium text-red-600 dark:border-red-500/30 dark:bg-red-500/10 dark:text-red-400"
                  >
                    <AlertCircle size={14} className="mt-0.5 shrink-0" aria-hidden="true" />
                    {error}
                  </p>
                )}

                <button
                  type="submit"
                  disabled={loading}
                  className="w-full rounded-xl bg-gradient-to-r from-blue-600 to-blue-500 px-4 py-3 text-sm font-semibold text-white shadow-lg shadow-blue-600/25 transition hover:from-blue-500 hover:to-blue-500 disabled:opacity-60"
                >
                  {loading ? 'Enviando...' : 'Enviar enlace de recuperación'}
                </button>
                <div className="text-center">
                  <Link
                    to="/acceso"
                    className="text-sm font-medium text-blue-600 hover:text-blue-500 dark:text-blue-400 dark:hover:text-blue-300"
                  >
                    ← Volver al inicio de sesión
                  </Link>
                </div>
              </form>
            </>
          )}
        </div>
      </div>
    </div>
  );
}
