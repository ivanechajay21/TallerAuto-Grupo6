import { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  ArrowLeft,
  ArrowRight,
  CheckCircle2,
  Copy,
  KeyRound,
  Loader2,
  Lock,
  QrCode,
  ShieldAlert,
  ShieldCheck,
  XCircle,
} from 'lucide-react';
import { activarMfa, configurarMfa, verifyMfa } from '../servicios/autenticacionServicio';
import type { MfaSetupData } from '../servicios/autenticacionServicio';
import { useToast } from '../componentes/interfaz/Avisos';
import ThemeToggle from '../componentes/BotonTema';
import { estiloCampo } from '../componentes/interfaz/Formulario';
import { cn } from '../lib/utilidades';

type Modo = 'verificar' | 'configurar' | 'recuperacion' | 'error';
type EstadoVerificacion = 'idle' | 'enviando' | 'exito';

export default function AccesoMfa() {
  const navigate = useNavigate();
  const toast = useToast();
  const challengeToken = sessionStorage.getItem('mfaChallenge') || '';
  const setupToken = sessionStorage.getItem('mfaSetup') || '';
  const remember = sessionStorage.getItem('mfaRemember') !== 'false';

  const iniciado = useRef(false);
  const verificando = useRef(false);
  const temporizador = useRef<number | null>(null);

  const [modo, setModo] = useState<Modo>(() =>
    !challengeToken && !setupToken ? 'error' : setupToken ? 'configurar' : 'verificar'
  );
  const [codigo, setCodigo] = useState('');
  const [error, setError] = useState(() =>
    !challengeToken && !setupToken
      ? 'No hay una verificación pendiente. Inicia sesión nuevamente.'
      : ''
  );
  const [cargando, setCargando] = useState(Boolean(setupToken));
  const [estado, setEstado] = useState<EstadoVerificacion>('idle');
  const [usandoRecuperacion, setUsandoRecuperacion] = useState(false);
  const [sacudir, setSacudir] = useState(false);
  const [setup, setSetup] = useState<MfaSetupData | null>(null);
  const [codigosRecuperacion, setCodigosRecuperacion] = useState<string[]>([]);
  const [copiado, setCopiado] = useState('');

  useEffect(() => {
    if (iniciado.current || !setupToken) return;
    iniciado.current = true;

    configurarMfa(setupToken)
      .then((data) => setSetup(data))
      .catch((err: any) => {
        setModo('error');
        setError(err?.response?.data?.message || 'No se pudo iniciar la configuración de MFA.');
      })
      .finally(() => setCargando(false));
  }, [setupToken]);

  useEffect(
    () => () => {
      if (temporizador.current !== null) {
        window.clearTimeout(temporizador.current);
      }
    },
    []
  );

  const limpiarYVolver = () => {
    if (temporizador.current !== null) window.clearTimeout(temporizador.current);
    sessionStorage.removeItem('mfaChallenge');
    sessionStorage.removeItem('mfaSetup');
    sessionStorage.removeItem('mfaRemember');
    navigate('/acceso');
  };

  const mostrarError = (mensaje: string) => {
    setEstado('idle');
    setError(mensaje);
    setCodigo('');
    setSacudir(true);
    if (temporizador.current !== null) window.clearTimeout(temporizador.current);
    temporizador.current = window.setTimeout(() => setSacudir(false), 450);
  };

  const handleVerificar = async (valor?: string) => {
    const codigoFinal = (valor ?? codigo).trim();
    if (!codigoFinal) {
      setError(usandoRecuperacion
        ? 'Ingresa uno de tus códigos de recuperación.'
        : 'Ingresa el código de 6 dígitos.');
      return;
    }
    if (!usandoRecuperacion && codigoFinal.length !== 6) {
      setError('El código debe tener 6 dígitos.');
      return;
    }
    if (verificando.current) return;

    verificando.current = true;
    setError('');
    setEstado('enviando');
    try {
      await verifyMfa(challengeToken, codigoFinal, remember);
      sessionStorage.removeItem('mfaChallenge');
      sessionStorage.removeItem('mfaRemember');
      setEstado('exito');
      temporizador.current = window.setTimeout(() => {
        toast.success('Acceso verificado', 'Segundo factor correcto.');
        navigate('/panel');
      }, 1300);
    } catch (err: any) {
      mostrarError(err?.response?.data?.message || 'El código no es válido o expiró.');
    } finally {
      verificando.current = false;
    }
  };

  const handleCodigoChange = (nuevo: string) => {
    setCodigo(nuevo);
    if (error) setError('');
    if (modo === 'verificar' && !usandoRecuperacion && nuevo.length === 6 && estado === 'idle') {
      void handleVerificar(nuevo);
    }
  };

  const handleActivar = async () => {
    if (codigo.trim().length !== 6) {
      setError('Ingresa el código de 6 dígitos que muestra tu aplicación.');
      return;
    }
    setError('');
    setCargando(true);
    try {
      const result = await activarMfa(setupToken, codigo.trim(), remember);
      sessionStorage.removeItem('mfaSetup');
      sessionStorage.removeItem('mfaRemember');
      setCodigosRecuperacion(result.recoveryCodes || []);
      setModo('recuperacion');
    } catch (err: any) {
      setError(err?.response?.data?.message || 'No se pudo activar MFA. Verifica el código.');
      setCodigo('');
      setSacudir(true);
      window.setTimeout(() => setSacudir(false), 450);
    } finally {
      setCargando(false);
    }
  };

  const alternarRecuperacion = () => {
    setUsandoRecuperacion((valor) => !valor);
    setCodigo('');
    setError('');
    setEstado('idle');
  };

  const copiar = async (valor: string, etiqueta: string) => {
    try {
      await navigator.clipboard.writeText(valor);
      setCopiado(etiqueta);
      window.setTimeout(() => setCopiado(''), 1800);
    } catch {
      setError('No se pudo copiar. Selecciona el texto manualmente.');
    }
  };

  const continuar = () => {
    sessionStorage.removeItem('mfaSetup');
    sessionStorage.removeItem('mfaRemember');
    navigate('/panel');
  };

  const puedeVerificar = usandoRecuperacion ? codigo.trim().length >= 6 : codigo.length === 6;

  return (
    <div className="relative flex min-h-dvh items-center justify-center overflow-hidden bg-slate-50 px-4 py-10 text-slate-900 dark:bg-slate-950 dark:text-slate-100">
      {/* Fondo: gradiente, rejilla y halos animados */}
      <div className="pointer-events-none absolute inset-0 bg-[radial-gradient(circle_at_18%_12%,rgba(59,130,246,0.16),transparent_42%),radial-gradient(circle_at_82%_18%,rgba(99,102,241,0.14),transparent_38%),radial-gradient(circle_at_50%_100%,rgba(16,185,129,0.10),transparent_45%)]" />
      <div className="pointer-events-none absolute inset-0 opacity-[0.04] [background-image:linear-gradient(to_right,#0f172a_1px,transparent_1px),linear-gradient(to_bottom,#0f172a_1px,transparent_1px)] [background-size:44px_44px] dark:opacity-[0.07] dark:[background-image:linear-gradient(to_right,#e2e8f0_1px,transparent_1px),linear-gradient(to_bottom,#e2e8f0_1px,transparent_1px)]" />
      <div className="pointer-events-none absolute -left-28 top-1/4 h-72 w-72 animate-float rounded-full bg-blue-500/15 blur-3xl" />
      <div
        className="pointer-events-none absolute -right-24 bottom-0 h-80 w-80 animate-float rounded-full bg-blue-500/15 blur-3xl"
        style={{ animationDelay: '1.4s' }}
      />

      <div className="absolute right-4 top-4 z-20">
        <ThemeToggle className="border-slate-200 bg-white/80 text-slate-600 shadow-sm backdrop-blur hover:border-slate-300 hover:bg-white hover:text-slate-900 dark:border-white/15 dark:bg-white/5 dark:text-slate-300 dark:hover:border-white/30 dark:hover:bg-white/10 dark:hover:text-white" />
      </div>

      <div className="relative w-full max-w-[440px] animate-slide-up">
        {/* Marca */}
        <div className="mb-5 flex items-center justify-between gap-3">
          <div className="flex items-center gap-3">
            <div className="relative flex h-11 w-11 items-center justify-center rounded-2xl bg-gradient-to-br from-blue-600 to-blue-500 text-white shadow-lg shadow-blue-600/30 ring-1 ring-white/40">
              <ShieldCheck size={22} />
              <span className="absolute -inset-1 -z-10 rounded-3xl bg-blue-500/20 blur-md" />
            </div>
            <div>
              <p className="text-lg font-extrabold tracking-tight">SIGTM</p>
              <p className="text-xs text-slate-500 dark:text-slate-400">Verificación de seguridad</p>
            </div>
          </div>
          <span className="hidden items-center gap-1.5 rounded-full border border-emerald-200 bg-emerald-50/80 px-2.5 py-1 text-[11px] font-bold uppercase tracking-wider text-emerald-700 sm:inline-flex dark:border-emerald-500/20 dark:bg-emerald-500/10 dark:text-emerald-300">
            <span className="h-1.5 w-1.5 rounded-full bg-emerald-500" />
            Conexión protegida
          </span>
        </div>

        {/* Tarjeta */}
        <div className="relative overflow-hidden rounded-[30px] border border-white/80 bg-white/90 p-6 shadow-[0_30px_90px_-35px_rgba(15,23,42,0.45)] backdrop-blur-xl sm:p-8 dark:border-white/10 dark:bg-slate-900/80 dark:shadow-black/60">
          <span className="absolute inset-x-0 top-0 h-1 bg-gradient-to-r from-blue-500 via-blue-500 to-emerald-400" />

          {modo === 'error' && (
            <div className="animate-fade-in text-center">
              <div className="mx-auto flex h-16 w-16 items-center justify-center rounded-2xl bg-red-50 text-red-600 dark:bg-red-500/10 dark:text-red-400">
                <ShieldAlert size={30} />
              </div>
              <h1 className="mt-5 text-2xl font-extrabold tracking-tight">No se pudo continuar</h1>
              <p className="mt-2 text-sm leading-relaxed text-slate-500 dark:text-slate-400">{error}</p>
              <button
                type="button"
                onClick={limpiarYVolver}
                className="mt-6 flex w-full items-center justify-center gap-2 rounded-2xl bg-gradient-to-r from-blue-600 to-blue-500 px-4 py-3 text-sm font-bold text-white shadow-lg shadow-blue-600/25 transition hover:from-blue-500 hover:to-blue-500"
              >
                <ArrowLeft size={16} /> Volver al acceso
              </button>
            </div>
          )}

          {modo === 'verificar' && (
            <div className="animate-fade-in">
              <div className="flex flex-col items-center text-center">
                <span className="inline-flex items-center gap-1.5 rounded-full border border-blue-100 bg-blue-50 px-3 py-1 text-[11px] font-bold uppercase tracking-[0.16em] text-blue-700 dark:border-blue-500/20 dark:bg-blue-500/10 dark:text-blue-300">
                  <KeyRound size={12} /> Segundo factor
                </span>

                <div className="relative mt-5 flex h-16 w-16 items-center justify-center">
                  <span className="absolute inset-0 rounded-2xl bg-blue-500/15 blur-lg" />
                  <span className="absolute inset-0 animate-ping rounded-2xl border border-blue-400/30" />
                  <div className="relative flex h-14 w-14 items-center justify-center rounded-2xl bg-gradient-to-br from-blue-600 to-blue-500 text-white shadow-lg shadow-blue-600/30">
                    <ShieldCheck size={26} />
                  </div>
                </div>

                <h1 className="mt-4 text-2xl font-extrabold tracking-tight">
                  Verificación en dos pasos
                </h1>
                <p className="mt-2 max-w-sm text-sm leading-relaxed text-slate-500 dark:text-slate-400">
                  {usandoRecuperacion
                    ? 'Ingresa uno de tus códigos de recuperación de 8 caracteres para continuar.'
                    : 'Abre Google Authenticator, Authy o tu aplicación de códigos y escribe el código de 6 dígitos.'}
                </p>
              </div>

              {estado === 'enviando' && <CargandoVerificacion />}
              {estado === 'exito' && (
                <ConfirmacionAnimada
                  titulo="Confirmado"
                  detalle="Acceso verificado. Entrando al sistema..."
                />
              )}

              {estado === 'idle' && (
                <>
                  {usandoRecuperacion ? (
                    <div className="mt-6">
                      <label
                        htmlFor="recovery-code"
                        className="mb-1.5 block text-center text-[11px] font-bold uppercase tracking-[0.16em] text-slate-500 dark:text-slate-400"
                      >
                        Código de recuperación
                      </label>
                      <input
                        id="recovery-code"
                        name="recovery-code"
                        autoFocus
                        value={codigo}
                        onChange={(event) =>
                          setCodigo(
                            event.target.value
                              .toUpperCase()
                              .replace(/[^A-Z0-9-]/g, '')
                              .slice(0, 9)
                          )
                        }
                        onKeyDown={(event) => {
                          if (event.key === 'Enter') {
                            event.preventDefault();
                            void handleVerificar();
                          }
                        }}
                        placeholder="ABCD-EFGH"
                        aria-invalid={error ? true : undefined}
                        aria-describedby={error ? 'mfa-error' : undefined}
                        className={cn(
                          estiloCampo,
                          'py-3.5 text-center text-lg font-bold tracking-[0.28em] placeholder:tracking-[0.22em]'
                        )}
                      />
                    </div>
                  ) : (
                    <CodigoOtp
                      valor={codigo}
                      onChange={handleCodigoChange}
                      error={Boolean(error)}
                      sacudir={sacudir}
                    />
                  )}

                  {error && <AlertaError mensaje={error} />}

                  <button
                    type="button"
                    onClick={() => void handleVerificar()}
                    disabled={!puedeVerificar}
                    className="mt-4 flex w-full items-center justify-center gap-2 rounded-2xl bg-gradient-to-r from-blue-600 to-blue-500 px-4 py-3 text-sm font-bold text-white shadow-lg shadow-blue-600/25 transition-all duration-300 hover:scale-[1.01] hover:from-blue-500 hover:to-blue-500 active:scale-[0.99] disabled:cursor-not-allowed disabled:opacity-45 disabled:hover:scale-100"
                  >
                    <ArrowRight size={16} />
                    {usandoRecuperacion ? 'Verificar código' : 'Verificar y entrar'}
                  </button>

                  <button
                    type="button"
                    onClick={alternarRecuperacion}
                    className="mt-3 flex w-full items-center justify-center gap-1.5 text-xs font-semibold text-blue-600 transition hover:text-blue-500 dark:text-blue-400 dark:hover:text-blue-300"
                  >
                    {usandoRecuperacion
                      ? 'Usar el código de 6 dígitos'
                      : '¿Usar un código de recuperación?'}
                  </button>

                  <button
                    type="button"
                    onClick={limpiarYVolver}
                    className="mt-4 flex w-full items-center justify-center gap-1.5 text-xs font-semibold text-slate-500 transition hover:text-slate-800 dark:text-slate-400 dark:hover:text-slate-200"
                  >
                    <ArrowLeft size={13} /> Volver al inicio de sesión
                  </button>
                </>
              )}
            </div>
          )}

          {modo === 'configurar' && (
            <div className="animate-fade-in">
              <div className="text-center">
                <span className="inline-flex items-center gap-1.5 rounded-full border border-blue-100 bg-blue-50 px-3 py-1 text-[11px] font-bold uppercase tracking-[0.16em] text-blue-700 dark:border-blue-500/20 dark:bg-blue-500/10 dark:text-blue-300">
                  <QrCode size={12} /> Configuración
                </span>
                <h1 className="mt-4 text-2xl font-extrabold tracking-tight">Protege tu cuenta</h1>
                <p className="mt-2 text-sm leading-relaxed text-slate-500 dark:text-slate-400">
                  Como administrador, necesitas configurar el segundo factor antes de entrar.
                </p>
              </div>

              {error && <AlertaError mensaje={error} />}

              {cargando && !setup && (
                <div className="mt-8 flex items-center justify-center gap-2 text-sm text-slate-500 dark:text-slate-400">
                  <Loader2 size={18} className="animate-spin" /> Generando configuración segura...
                </div>
              )}

              {setup && (
                <>
                  <div className="mt-5 rounded-2xl border border-slate-200 bg-white p-3 shadow-inner dark:border-slate-700 dark:bg-white">
                    <img
                      src={setup.qrImage}
                      alt="Código QR para Google Authenticator"
                      className="mx-auto h-44 w-44"
                    />
                  </div>
                  <p className="mt-3 text-center text-xs text-slate-500 dark:text-slate-400">
                    Escanea el QR con Google Authenticator o Authy.
                  </p>

                  <div className="mt-3 rounded-xl border border-slate-200 bg-slate-50/80 p-3 dark:border-slate-700 dark:bg-slate-800/60">
                    <p className="text-[11px] font-bold uppercase tracking-wider text-slate-500 dark:text-slate-400">
                      Clave manual
                    </p>
                    <div className="mt-1 flex items-center justify-between gap-2">
                      <code className="break-all text-xs font-semibold text-blue-700 dark:text-cyan-300">
                        {setup.secret}
                      </code>
                      <button
                        type="button"
                        onClick={() => void copiar(setup.secret, 'secreto')}
                        className="shrink-0 rounded-lg p-1.5 text-slate-500 transition hover:bg-slate-100 hover:text-slate-700 dark:text-slate-400 dark:hover:bg-slate-700 dark:hover:text-white"
                        aria-label="Copiar clave manual"
                      >
                        {copiado === 'secreto' ? <CheckCircle2 size={15} /> : <Copy size={15} />}
                      </button>
                    </div>
                  </div>

                  <div className="mt-4">
                    <p className="text-center text-[11px] font-bold uppercase tracking-[0.16em] text-slate-500 dark:text-slate-400">
                      Código de 6 dígitos
                    </p>
                    <CodigoOtp
                      valor={codigo}
                      onChange={handleCodigoChange}
                      error={Boolean(error)}
                      sacudir={sacudir}
                      autoFocus={false}
                    />
                  </div>

                  <button
                    type="button"
                    onClick={() => void handleActivar()}
                    disabled={codigo.length !== 6 || cargando}
                    className="mt-4 flex w-full items-center justify-center gap-2 rounded-2xl bg-gradient-to-r from-blue-600 to-blue-500 px-4 py-3 text-sm font-bold text-white shadow-lg shadow-blue-600/25 transition-all duration-300 hover:scale-[1.01] hover:from-blue-500 hover:to-blue-500 active:scale-[0.99] disabled:cursor-not-allowed disabled:opacity-45 disabled:hover:scale-100"
                  >
                    {cargando ? <Loader2 size={16} className="animate-spin" /> : <ShieldCheck size={16} />}
                    Activar MFA
                  </button>

                  <button
                    type="button"
                    onClick={limpiarYVolver}
                    className="mt-4 flex w-full items-center justify-center gap-1.5 text-xs font-semibold text-slate-500 transition hover:text-slate-800 dark:text-slate-400 dark:hover:text-slate-200"
                  >
                    <ArrowLeft size={13} /> Cancelar y volver
                  </button>
                </>
              )}
            </div>
          )}

          {modo === 'recuperacion' && (
            <div className="animate-fade-in">
              <ConfirmacionAnimada
                titulo="Cuenta protegida"
                detalle="El segundo factor quedó activado correctamente."
              />
              <p className="mt-3 text-center text-sm leading-relaxed text-slate-500 dark:text-slate-400">
                Guarda estos códigos en un lugar seguro. Cada uno sirve una sola vez si pierdes
                tu aplicación autenticadora.
              </p>
              <div className="mt-4 grid grid-cols-2 gap-2">
                {codigosRecuperacion.map((code) => (
                  <code
                    key={code}
                    className="rounded-xl border border-slate-200 bg-slate-50 px-2 py-2.5 text-center text-xs font-bold tracking-wider text-slate-700 dark:border-slate-700 dark:bg-slate-800/70 dark:text-slate-200"
                  >
                    {code}
                  </code>
                ))}
              </div>
              <button
                type="button"
                onClick={() => void copiar(codigosRecuperacion.join('\n'), 'codigos')}
                className="mt-3 flex w-full items-center justify-center gap-2 rounded-xl border border-slate-200 px-4 py-2.5 text-xs font-semibold text-slate-600 transition hover:bg-slate-100 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800"
              >
                {copiado === 'codigos' ? <CheckCircle2 size={14} /> : <Copy size={14} />}
                Copiar todos los códigos
              </button>
              <button
                type="button"
                onClick={continuar}
                className="mt-4 flex w-full items-center justify-center gap-2 rounded-2xl bg-gradient-to-r from-blue-600 to-blue-500 px-4 py-3 text-sm font-bold text-white shadow-lg shadow-blue-600/25 transition hover:from-blue-500 hover:to-blue-500"
              >
                Entrar al sistema <ArrowRight size={16} />
              </button>
            </div>
          )}
        </div>

        <p className="mt-5 flex items-center justify-center gap-1.5 text-center text-[11px] text-slate-400 dark:text-slate-500">
          <Lock size={12} /> Tus códigos se verifican en el servidor y nunca se guardan en el
          navegador.
        </p>
      </div>
    </div>
  );
}

interface CodigoOtpProps {
  valor: string;
  onChange: (valor: string) => void;
  error?: boolean;
  sacudir?: boolean;
  autoFocus?: boolean;
}

/** Cajas OTP de 6 dígitos con entrada oculta, pegado y animación por dígito. */
function CodigoOtp({ valor, onChange, error, sacudir, autoFocus = true }: CodigoOtpProps) {
  const inputRef = useRef<HTMLInputElement>(null);
  const digitos = Array.from({ length: 6 }, (_, indice) => valor[indice] ?? '');
  const activo = Math.min(valor.length, 5);

  useEffect(() => {
    if (autoFocus) inputRef.current?.focus();
  }, [autoFocus]);

  useEffect(() => {
    if (error) inputRef.current?.focus();
  }, [error]);

  return (
    <div
      className={cn('relative mt-6', sacudir && 'animate-shake')}
      onClick={() => inputRef.current?.focus()}
    >
      <input
        ref={inputRef}
        value={valor}
        onChange={(event) => onChange(event.target.value.replace(/\D/g, '').slice(0, 6))}
        inputMode="numeric"
        autoComplete="one-time-code"
        maxLength={6}
        name="codigo-verificacion"
        aria-label="Código de verificación de 6 dígitos"
        aria-invalid={error ? true : undefined}
        aria-describedby={error ? 'mfa-error' : undefined}
        className="absolute inset-0 z-10 h-full w-full cursor-text bg-transparent text-transparent caret-transparent outline-none"
      />
      <div className="flex justify-center gap-2 sm:gap-3" aria-hidden="true">
        {digitos.map((digito, indice) => (
          <div
            key={indice}
            className={cn(
              'relative flex h-14 w-11 items-center justify-center rounded-2xl border-2 bg-white text-2xl font-extrabold transition-all duration-200 sm:h-16 sm:w-12 dark:bg-slate-950/70',
              digito
                ? 'border-blue-500 text-slate-900 shadow-[0_0_0_4px_rgba(59,130,246,0.12)] dark:border-blue-400 dark:text-white'
                : 'border-slate-200 text-slate-300 dark:border-slate-700 dark:text-slate-600',
              error && 'border-red-300 dark:border-red-500/60',
              indice === activo && !digito && 'border-blue-400 ring-4 ring-blue-500/10 dark:border-blue-500'
            )}
          >
            {digito ? (
              <span key={digito} className="animate-otp-pop">
                {digito}
              </span>
            ) : (
              indice === activo && (
                <span className="h-6 w-0.5 animate-pulse rounded-full bg-blue-500/70" />
              )
            )}
          </div>
        ))}
      </div>
      <p className="mt-2 text-center text-[11px] text-slate-400 dark:text-slate-500">
        Pega el código o escríbelo dígito a dígito.
      </p>
    </div>
  );
}

function CargandoVerificacion() {
  return (
    <div
      className="flex flex-col items-center py-8 text-center animate-fade-in"
      role="status"
      aria-live="polite"
    >
      <div className="relative flex h-20 w-20 items-center justify-center">
        <span className="absolute inset-0 rounded-full border-4 border-blue-100 dark:border-blue-500/15" />
        <span className="absolute inset-0 animate-spin rounded-full border-4 border-transparent border-r-blue-500 border-t-blue-600" />
        <ShieldCheck size={26} className="text-blue-600 dark:text-blue-400" />
      </div>
      <p className="mt-5 text-lg font-extrabold">Cargando...</p>
      <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">
        Verificando tu código de seguridad
      </p>
      <div className="mt-5 h-1.5 w-44 overflow-hidden rounded-full bg-slate-100 dark:bg-slate-800">
        <div className="h-full w-1/3 animate-loading-bar rounded-full bg-gradient-to-r from-blue-500 to-blue-500" />
      </div>
    </div>
  );
}

function ConfirmacionAnimada({ titulo, detalle }: { titulo: string; detalle?: string }) {
  return (
    <div
      className="flex flex-col items-center py-6 text-center animate-zoom-in"
      role="status"
      aria-live="polite"
    >
      <div className="relative flex h-20 w-20 items-center justify-center rounded-full bg-emerald-50 animate-success-ring dark:bg-emerald-500/10">
        <span className="absolute inset-0 animate-ping rounded-full border border-emerald-400/30" />
        <svg viewBox="0 0 52 52" className="h-12 w-12 text-emerald-500" aria-hidden="true">
          <path
            fill="none"
            stroke="currentColor"
            strokeWidth="4"
            strokeLinecap="round"
            strokeLinejoin="round"
            d="M14 27l8 8 16-18"
            className="animate-check-draw"
          />
        </svg>
      </div>
      <p className="mt-5 text-xl font-extrabold tracking-tight text-slate-900 dark:text-white">
        {titulo}
      </p>
      {detalle && (
        <p className="mt-1 max-w-xs text-sm leading-relaxed text-slate-500 dark:text-slate-400">
          {detalle}
        </p>
      )}
    </div>
  );
}

function AlertaError({ mensaje }: { mensaje: string }) {
  return (
    <div
      id="mfa-error"
      role="alert"
      className="mt-4 flex items-start gap-2.5 rounded-xl border border-red-200 bg-red-50/90 p-3.5 text-xs text-red-700 animate-slide-up dark:border-red-500/30 dark:bg-red-500/10 dark:text-red-300"
    >
      <XCircle size={16} className="mt-0.5 shrink-0" aria-hidden="true" />
      <span className="flex-1 font-medium leading-relaxed">{mensaje}</span>
    </div>
  );
}
