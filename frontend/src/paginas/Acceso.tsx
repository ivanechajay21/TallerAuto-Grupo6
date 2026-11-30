import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { login, getCurrentUser } from '../servicios/autenticacionServicio';
import {
  Lock,
  User,
  Eye,
  EyeOff,
  Wrench,
  ShieldCheck,
  Sparkles,
  ArrowRight,
  Gauge,
  CalendarCheck,
  ClipboardList,
  CheckCircle2,
  Cog,
  Settings,
  Users,
  Send,
  MessageCircle,
  X,
  AlertCircle,
} from 'lucide-react';
import { useToast } from '../componentes/interfaz/Avisos';
import ThemeToggle from '../componentes/BotonTema';
import RegistroUsuario from '../componentes/RegistroUsuario';
import { CampoFormulario, estiloCampo } from '../componentes/interfaz/Formulario';
import { crearSolicitudDemo } from '../servicios/solicitudesDemoServicio';
import { cn } from '../lib/utilidades';

// Número comercial para el botón de WhatsApp. Se puede cambiar por la variable
// de entorno VITE_WHATSAPP_VENTAS al compilar el frontend.
const WHATSAPP_VENTAS = String(
  import.meta.env.VITE_WHATSAPP_VENTAS ?? '51947310432'
).replace(/\D/g, '');

const CARACTERISTICAS_PLAN = [
  'Recepción Digital 360°',
  'Órdenes de Trabajo y Repuestos',
  'Agenda & Citas en Vivo',
  'Control de Inventario',
  'Roles administrativos y seguridad',
  'Soporte técnico vía WhatsApp',
];

const PLANES = [  {
    nombre: 'Plan Taller Pro',
    precio: 250,
    usuarios: 'Hasta 25 usuarios incluidos',
    destacado: false,
    extras: [] as string[],
  },
  {
    nombre: 'Plan Taller Empresa',
    precio: 500,
    usuarios: 'Hasta 50 usuarios disponibles mensualmente',
    destacado: true,
    extras: ['Soporte prioritario', 'Acompañamiento en la puesta en marcha'],
  },
];

export default function Login() {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [remember, setRemember] = useState(true);
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [entering, setEntering] = useState(false);
  const [leaving, setLeaving] = useState(false);
  const [granted, setGranted] = useState(false);
  const [progress, setProgress] = useState(0);
  const [userName, setUserName] = useState('');
  const [registroAbierto, setRegistroAbierto] = useState(false);
  const [planesAbiertos, setPlanesAbiertos] = useState(false);
  const [demo, setDemo] = useState({
    nombre: '',
    taller: '',
    whatsapp: '',
    email: '',
    plan: '',
    mensaje: '',
  });
  const [demoEnviando, setDemoEnviando] = useState(false);
  const [demoEnviado, setDemoEnviado] = useState(false);
  const [demoError, setDemoError] = useState('');

  useEffect(() => {
    if (!planesAbiertos) return;
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setPlanesAbiertos(false);
    };
    window.addEventListener('keydown', onKeyDown);
    return () => {
      document.body.style.overflow = previousOverflow;
      window.removeEventListener('keydown', onKeyDown);
    };
  }, [planesAbiertos]);
  const navigate = useNavigate();
  const toast = useToast();

  // Cuenta 0 -> 100 mientras el overlay de ingreso está visible.
  useEffect(() => {
    if (!entering) return;
    setProgress(0);
    setGranted(false);
    const duration = 900;
    const start = performance.now();
    let frame = 0;
    const tick = (now: number) => {
      const value = Math.min(100, Math.round(((now - start) / duration) * 100));
      setProgress(value);
      if (value < 100) {
        frame = requestAnimationFrame(tick);
      } else {
        setGranted(true);
      }
    };
    frame = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(frame);
  }, [entering]);

  // Secuencia de salida: cierra el obturador y navega al panel.
  useEffect(() => {
    if (!entering) return;
    const closeTimer = window.setTimeout(() => setLeaving(true), 1400);
    const goTimer = window.setTimeout(() => {
      navigate('/panel');
      setEntering(false);
      setLeaving(false);
      setGranted(false);
    }, 1900);
    return () => {
      window.clearTimeout(closeTimer);
      window.clearTimeout(goTimer);
    };
  }, [entering, navigate]);

  const handleLogin = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    setLoading(true);

    try {
      const result = await login(username.trim(), password, remember);
      if (result.mfaRequired && result.challengeToken) {
        sessionStorage.setItem('mfaChallenge', result.challengeToken);
        sessionStorage.setItem('mfaRemember', String(remember));
        navigate('/mfa');
        return;
      }
      if (result.mfaSetupRequired && result.setupToken) {
        sessionStorage.setItem('mfaSetup', result.setupToken);
        sessionStorage.setItem('mfaRemember', String(remember));
        navigate('/mfa');
        return;
      }
      if (!result.username) {
        setError(result.message || 'No se pudo completar el inicio de sesión.');
        return;
      }
      // Animación de ingreso: overlay "HUD" antes de entrar al panel.
      const user = getCurrentUser();
      setUserName(user?.name || user?.username || '');
      toast.success('¡Bienvenido al sistema!', 'Sesión iniciada correctamente.');
      setEntering(true);
    } catch (err: any) {
      const message =
        err?.response?.data?.message
        || (err?.response?.status === 401
          ? 'Usuario o contraseña incorrectos.'
          : 'No se pudo conectar con el servidor.');
      setError(message);
    } finally {
      setLoading(false);
    }
  };

  const enviarDemo = async (event: FormEvent) => {
    event.preventDefault();
    setDemoError('');
    setDemoEnviando(true);
    try {
      await crearSolicitudDemo({
        nombre: demo.nombre,
        taller: demo.taller,
        whatsapp: demo.whatsapp,
        email: demo.email,
        plan: demo.plan || undefined,
        mensaje: demo.mensaje || undefined,
      });
      setDemoEnviado(true);
    } catch (err: any) {
      setDemoError(
        err?.response?.data?.message ||
          'No se pudo enviar la solicitud. Revisa los datos e inténtalo de nuevo.'
      );
    } finally {
      setDemoEnviando(false);
    }
  };

  const propsErrorAcceso = error
    ? { 'aria-invalid': true as const, 'aria-describedby': 'login-error' }
    : {};
  const propsErrorDemo = demoError
    ? { 'aria-invalid': true as const, 'aria-describedby': 'demo-error' }
    : {};

  return (
    <div className="relative min-h-dvh w-full lg:grid lg:grid-cols-2 xl:grid-cols-[1.15fr_1fr] bg-slate-950 text-slate-100">
      {/* PANEL IZQUIERDO: Branding y Beneficios (Solo en pantallas grandes) */}
      <div className="relative hidden flex-col justify-between overflow-y-auto bg-gradient-to-br from-slate-950 via-[#070e24] to-[#040817] p-8 lg:flex lg:p-12 xl:p-14">
        {/* Cabecera Superior Izquierda */}
        <div className="relative z-10 flex items-center justify-between">
          <div className="flex items-center gap-3.5">
            <div className="flex h-11 w-11 items-center justify-center rounded-2xl bg-gradient-to-br from-blue-500 to-blue-600 text-white shadow-lg shadow-blue-500/25 ring-1 ring-white/30 backdrop-blur-md">
              <Wrench size={22} className="stroke-[2.2]" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <p className="text-xl font-extrabold tracking-tight text-white">SIGTM</p>
                <span className="rounded-full bg-blue-500/20 px-2 py-0.5 text-[11px] font-bold text-blue-300 ring-1 ring-blue-400/30">
                  PRO
                </span>
              </div>
              <p className="text-xs font-medium text-slate-400">
                Sistema Integral de Gestión de Taller Mecánico
              </p>
            </div>
          </div>
          <ThemeToggle className="border-white/15 bg-white/5 text-slate-300 hover:border-white/30 hover:bg-white/10 hover:text-white" />
        </div>

        {/* Contenido Central Hero */}
        <div className="relative z-10 my-auto py-8">
          <div className="inline-flex items-center gap-2 rounded-full border border-blue-500/30 bg-blue-500/10 px-3.5 py-1.5 text-xs font-semibold text-blue-300 backdrop-blur-md shadow-inner">
            <Sparkles size={13} className="text-cyan-400" />
            Sistema de gestión automotriz de nueva generación
          </div>

          <h1 className="mt-5 text-3xl font-extrabold leading-[1.15] tracking-tight text-white xl:text-5xl">
            Control total de tu taller,{' '}
            <span className="bg-gradient-to-r from-blue-400 via-sky-300 to-blue-300 bg-clip-text text-transparent">
              en tiempo real.
            </span>
          </h1>

          <p className="mt-4 max-w-lg text-sm leading-relaxed text-slate-300/80 sm:text-base">
            Digitaliza la recepción de unidades, gestiona órdenes de trabajo mecánicas,
            controla inventario y emite comprobantes desde una sola plataforma.
          </p>

          {/* Lista de Módulos y Beneficios Clave */}
          <div className="mt-8 grid grid-cols-1 gap-3.5 sm:grid-cols-2">
            {[
              {
                icon: Gauge,
                title: 'Recepción Digital 360°',
                desc: 'Inspección visual de daños y registro de fotos en vivo.',
                color: 'text-blue-400',
              },
              {
                icon: ClipboardList,
                title: 'Órdenes de Trabajo',
                desc: 'Seguimiento por mecánico, repuestos y diagnóstico.',
                color: 'text-blue-400',
              },
              {
                icon: CalendarCheck,
                title: 'Agenda & Citas en Vivo',
                desc: 'Organización de bahías y citas sin solapamientos.',
                color: 'text-cyan-400',
              },
              {
                icon: ShieldCheck,
                title: 'Seguridad y Auditoría',
                desc: 'Roles administrativos y control de trazabilidad.',
                color: 'text-emerald-400',
              },
            ].map((feature) => (
              <div
                key={feature.title}
                className="group rounded-2xl border border-white/10 bg-white/[0.03] p-4 backdrop-blur-md transition-all duration-300 hover:border-blue-500/40 hover:bg-white/[0.07] hover:-translate-y-0.5"
              >
                <div className="flex items-center gap-3">
                  <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-white/5 ring-1 ring-white/10 group-hover:bg-white/10 transition-colors">
                    <feature.icon className={cn('transition-transform duration-300 group-hover:scale-110', feature.color)} size={19} />
                  </div>
                  <div>
                    <p className="text-xs font-bold text-slate-200">{feature.title}</p>
                    <p className="text-[11px] leading-tight text-slate-400 mt-0.5">{feature.desc}</p>
                  </div>
                </div>
              </div>
            ))}
          </div>

        </div>

        {/* Pie Inferior Izquierdo */}
        <div className="relative z-10 flex items-center justify-between border-t border-white/10 pt-4 text-xs text-slate-500">
          <div className="flex items-center gap-2">
            <span className="h-2 w-2 rounded-full bg-emerald-500" />
            <span>Servidores operativos</span>
          </div>
          <span>© 2026 SIGTM</span>
        </div>
      </div>

      {/* PANEL DERECHO: Formulario de Login 100% Responsive */}
      <div className="relative flex min-h-dvh w-full flex-col items-center justify-center bg-slate-50 p-4 sm:p-6 md:p-8 lg:p-12 dark:bg-[#080d1a]">
        {/* Toggle de Tema flotante superior para móvil */}
        <div className="absolute right-4 top-4 sm:right-6 sm:top-6 lg:hidden">
          <ThemeToggle />
        </div>

        <div className="w-full max-w-md py-6 sm:py-8">
          {/* Logo y Encabezado para pantallas móviles */}
          <div className="mb-6 flex flex-col items-center text-center lg:hidden">
            <div className="flex h-12 w-12 items-center justify-center rounded-2xl bg-gradient-to-br from-blue-600 to-blue-500 text-white shadow-lg shadow-blue-500/30 ring-1 ring-white/20">
              <Wrench size={22} />
            </div>
            <h2 className="mt-3 text-2xl font-extrabold tracking-tight text-slate-900 dark:text-white">
              SIGTM
            </h2>
            <p className="text-xs text-slate-500 dark:text-slate-400">
              Sistema Integral de Gestión de Taller
            </p>
          </div>

          {/* Tarjeta de Formulario Principal */}
          <div className="rounded-3xl border border-slate-200/90 bg-white p-6 shadow-xl shadow-slate-200/50 backdrop-blur-xl sm:p-8 md:p-9 dark:border-slate-800/80 dark:bg-slate-900/95 dark:shadow-black/60">
            {/* Título y Bienvenida */}
            <div className="mb-6">
              <div className="inline-flex items-center gap-1.5 rounded-lg bg-blue-50 px-2.5 py-1 text-xs font-semibold text-blue-700 dark:bg-blue-500/10 dark:text-blue-400">
                <Lock size={12} /> Acceso Seguro
              </div>
              <h2 className="mt-2.5 text-2xl font-bold tracking-tight text-slate-900 dark:text-white sm:text-3xl">
                Iniciar Sesión
              </h2>
              <p className="mt-1 text-xs text-slate-500 dark:text-slate-400 sm:text-sm">
                Ingresa tus credenciales para acceder al panel del taller.
              </p>
            </div>

            {/* Mensaje de Error */}
            {error && (
              <div
                id="login-error"
                role="alert"
                className="mb-5 flex items-start gap-2.5 rounded-xl border border-red-200 bg-red-50/90 p-3.5 text-xs text-red-700 dark:border-red-500/30 dark:bg-red-500/10 dark:text-red-400 animate-slide-up"
              >
                <AlertCircle size={15} className="mt-0.5 shrink-0" aria-hidden="true" />
                <span className="flex-1 font-medium leading-relaxed">{error}</span>
              </div>
            )}

            {/* Formulario */}
            <form onSubmit={handleLogin} className="space-y-4">
              {/* Campo Usuario */}
              <div>
                <label
                  htmlFor="username"
                  className="mb-1.5 block text-xs font-bold uppercase tracking-wider text-slate-700 dark:text-slate-300"
                >
                  Usuario o Correo
                </label>
                <div className="relative">
                  <User
                    size={17}
                    aria-hidden="true"
                    className="pointer-events-none absolute inset-y-0 left-3.5 my-auto text-slate-400"
                  />
                  <input
                    id="username"
                    name="username"
                    type="text"
                    value={username}
                    onChange={(e) => setUsername(e.target.value)}
                    className={cn(estiloCampo, 'pl-10')}
                    placeholder="Ingresa tu usuario"
                    autoComplete="username"
                    maxLength={50}
                    required
                    {...propsErrorAcceso}
                  />
                </div>
              </div>

              {/* Campo Contraseña */}
              <div>
                <div className="mb-1.5 flex items-center justify-between gap-3">
                  <label
                    htmlFor="password"
                    className="block text-xs font-bold uppercase tracking-wider text-slate-700 dark:text-slate-300"
                  >
                    Contraseña
                  </label>
                  <Link
                    to="/olvidar-contrasena"
                    className="text-xs font-semibold text-blue-600 transition hover:text-blue-500 dark:text-blue-400 dark:hover:text-blue-300"
                  >
                    ¿Olvidaste tu clave?
                  </Link>
                </div>
                <div className="relative">
                  <Lock
                    size={17}
                    aria-hidden="true"
                    className="pointer-events-none absolute inset-y-0 left-3.5 my-auto text-slate-400"
                  />
                  <input
                    id="password"
                    name="password"
                    type={showPassword ? 'text' : 'password'}
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    className={cn(estiloCampo, 'pl-10 pr-11')}
                    placeholder="••••••••"
                    autoComplete="current-password"
                    maxLength={72}
                    required
                    {...propsErrorAcceso}
                  />
                  <button
                    type="button"
                    onClick={() => setShowPassword(!showPassword)}
                    className="absolute inset-y-0 right-2 my-auto rounded-lg p-1.5 text-slate-400 transition-colors hover:text-slate-600 dark:hover:text-slate-200"
                    aria-label={showPassword ? 'Ocultar contraseña' : 'Mostrar contraseña'}
                  >
                    {showPassword ? <EyeOff size={17} /> : <Eye size={17} />}
                  </button>
                </div>
              </div>

              {/* Recordar Sesión */}
              <div className="flex items-center justify-between pt-1">
                <label
                  htmlFor="remember"
                  className="flex cursor-pointer select-none items-center gap-2"
                >
                  <input
                    id="remember"
                    name="remember"
                    type="checkbox"
                    checked={remember}
                    onChange={(e) => setRemember(e.target.checked)}
                    className="h-4 w-4 rounded border-slate-300 text-blue-600 focus:ring-blue-500 dark:border-slate-700 dark:bg-slate-800 dark:focus:ring-offset-slate-900"
                  />
                  <span className="text-xs font-medium text-slate-600 dark:text-slate-400">
                    Mantener sesión iniciada
                  </span>
                </label>
              </div>

              {/* Botón Principal de Inicio de Sesión */}
              <button
                type="submit"
                disabled={loading || entering}
                className="group relative flex w-full items-center justify-center gap-2 rounded-xl bg-gradient-to-r from-blue-600 via-blue-500 to-blue-700 px-4 py-3 text-sm font-bold text-white shadow-lg shadow-blue-600/30 transition-all duration-300 hover:scale-[1.01] hover:from-blue-500 hover:via-blue-500 hover:to-blue-600 hover:shadow-blue-500/40 active:scale-[0.99] disabled:cursor-not-allowed disabled:opacity-60"
              >
                {loading ? (
                  <div className="flex items-center gap-2">
                    <svg className="h-4 w-4 animate-spin text-white" viewBox="0 0 24 24" fill="none">
                      <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" />
                      <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z" />
                    </svg>
                    <span>Verificando credenciales...</span>
                  </div>
                ) : (
                  <>
                    <span>Entrar al Sistema</span>
                    <ArrowRight size={16} className="transition-transform duration-300 group-hover:translate-x-1" />
                  </>
                )}
              </button>
            </form>

            <div className="mt-5 flex items-center gap-3">
              <span className="h-px flex-1 bg-slate-200 dark:bg-slate-800" />
              <span className="text-[11px] font-semibold uppercase tracking-wider text-slate-400 dark:text-slate-500">
                ¿Nuevo en SIGTM?
              </span>
              <span className="h-px flex-1 bg-slate-200 dark:bg-slate-800" />
            </div>
            <p className="mt-3 text-center text-sm text-slate-500 dark:text-slate-400">
              ¿No tienes cuenta?{' '}
              <button
                type="button"
                onClick={() => setRegistroAbierto(true)}
                className="font-semibold text-blue-600 transition hover:text-blue-500 dark:text-blue-400 dark:hover:text-blue-300"
              >
                Regístrate aquí
              </button>
            </p>
          </div>
        </div>
      </div>

      {/* Overlay de ingreso: animación "HUD del taller" tras validar credenciales */}
      {entering && (
        <div
          className={cn(
            'fixed inset-0 z-[100] overflow-hidden bg-slate-950',
            leaving && 'pointer-events-none'
          )}
        >
          {/* Fondo */}
          <div className="absolute inset-0 bg-gradient-to-br from-blue-950 via-slate-900 to-slate-950" />
          <div className="absolute -left-40 -top-40 h-[30rem] w-[30rem] rounded-full bg-blue-600/20 blur-3xl animate-float" />
          <div className="absolute -bottom-32 -right-32 h-[30rem] w-[30rem] rounded-full bg-blue-600/20 blur-3xl" />
          <div className="absolute left-1/3 top-1/3 h-72 w-72 rounded-full bg-sky-500/10 blur-3xl" />
          <div className="absolute inset-0 bg-[radial-gradient(circle_at_center,transparent_35%,rgba(2,6,23,0.65)_100%)]" />

          {/* Engranajes girando de fondo */}
          <Cog className="absolute left-[7%] top-[15%] h-44 w-44 text-blue-400/[0.08] animate-gear" strokeWidth={1.1} />
          <Settings className="absolute right-[9%] top-[22%] h-28 w-28 text-blue-300/[0.09] animate-gear-rev" strokeWidth={1.1} />
          <Cog className="absolute bottom-[14%] left-[20%] h-24 w-24 text-sky-300/[0.09] animate-gear-rev" strokeWidth={1.1} />
          <Settings className="absolute bottom-[16%] right-[15%] h-36 w-36 text-blue-400/[0.08] animate-gear" strokeWidth={1.1} />

          {/* Contenido central */}
          <div
            className={cn(
              'relative flex h-full w-full flex-col items-center justify-center transition-all duration-500 ease-out',
              leaving && 'scale-110 opacity-0 blur-[3px]'
            )}
          >
            {/* Anillo de progreso + logo */}
            <div className="relative flex h-40 w-40 items-center justify-center">
              {/* pulsos */}
              <span className="absolute h-28 w-28 rounded-full bg-blue-500/20 animate-ping" />
              <span className="absolute h-28 w-28 rounded-full bg-blue-500/20 animate-ping" style={{ animationDelay: '280ms' }} />

              {/* anillo de progreso enlazado al contador */}
              <svg className="absolute inset-0 h-full w-full -rotate-90" viewBox="0 0 120 120">
                <defs>
                  <linearGradient id="login-ring" x1="0%" y1="0%" x2="100%" y2="100%">
                    <stop offset="0%" stopColor="#38bdf8" />
                    <stop offset="100%" stopColor="#818cf8" />
                  </linearGradient>
                </defs>
                <circle cx="60" cy="60" r="54" fill="none" stroke="rgba(255,255,255,0.10)" strokeWidth="4" />
                <circle
                  cx="60"
                  cy="60"
                  r="54"
                  fill="none"
                  stroke="url(#login-ring)"
                  strokeWidth="4"
                  strokeLinecap="round"
                  strokeDasharray={339.3}
                  strokeDashoffset={339.3 * (1 - progress / 100)}
                  style={{ transition: 'stroke-dashoffset 100ms linear', filter: 'drop-shadow(0 0 6px rgba(56,189,248,0.55))' }}
                />
              </svg>

              {/* aro dentado que gira */}
              <span className="absolute h-[8.5rem] w-[8.5rem] rounded-full border border-dashed border-blue-300/20 animate-gear" />

              {/* logo con brillo metálico */}
              <div className="relative flex h-20 w-20 items-center justify-center overflow-hidden rounded-2xl bg-gradient-to-br from-blue-500 to-blue-600 shadow-2xl shadow-blue-600/40 ring-1 ring-white/20 animate-zoom-in">
                <Wrench className="h-9 w-9 text-white" strokeWidth={2.2} />
                <span className="pointer-events-none absolute inset-y-0 -left-1/3 w-1/3 -skew-x-12 bg-white/35 blur-[2px] animate-shine" />
              </div>

              {/* check de éxito */}
              <div
                className={cn(
                  'absolute -bottom-1 -right-1 flex h-10 w-10 items-center justify-center rounded-full bg-emerald-500 shadow-lg shadow-emerald-500/50',
                  granted ? 'animate-check-pop' : 'scale-0 opacity-0'
                )}
              >
                <svg viewBox="0 0 24 24" className="h-5 w-5">
                  <path
                    d="M5 13l4 4L19 7"
                    fill="none"
                    stroke="#fff"
                    strokeWidth="3.2"
                    strokeLinecap="round"
                    strokeLinejoin="round"
                    className={granted ? 'animate-check-draw' : ''}
                  />
                </svg>
              </div>
            </div>

            {/* Marca SIGTM con letras escalonadas */}
            <div className="mt-8 flex items-end">
              {'SIGTM'.split('').map((letter, index) => (
                <span
                  key={index}
                  className="animate-letter text-3xl font-extrabold tracking-tight text-white"
                  style={{ animationDelay: `${index * 80}ms` }}
                >
                  {letter}
                </span>
              ))}
            </div>
            <p
              className="mt-1.5 animate-fade-in text-[11px] font-semibold uppercase tracking-[0.35em] text-blue-200/70"
              style={{ animationDelay: '320ms' }}
            >
              Taller Mecánico
            </p>

            {/* Estado + barra de progreso */}
            <div className="mt-9 flex w-64 flex-col items-center">
              <div className="flex w-full items-center justify-between text-[11px] font-semibold uppercase tracking-widest">
                <span className={cn('transition-colors duration-300', granted ? 'text-emerald-300' : 'text-blue-100/70')}>
                  {granted ? 'Acceso concedido' : 'Iniciando sesión'}
                </span>
                <span className="tabular-nums text-blue-100/90">{progress}%</span>
              </div>
              <div className="mt-2 h-1 w-full overflow-hidden rounded-full bg-white/10">
                <div
                  className="h-full rounded-full bg-gradient-to-r from-sky-400 to-blue-400"
                  style={{ width: `${progress}%`, transition: 'width 100ms linear' }}
                />
              </div>
              <p className="mt-4 h-5 text-center text-sm font-semibold text-blue-100/90">
                {granted
                  ? userName
                    ? `¡Bienvenido, ${userName}!`
                    : '¡Bienvenido!'
                  : 'Preparando tu espacio de trabajo…'}
              </p>
            </div>
          </div>

          {/* Cierre tipo obturador (salida hacia el panel) */}
          <div
            className={cn(
              'pointer-events-none absolute inset-x-0 top-0 h-1/2 bg-gradient-to-b from-slate-900 to-slate-950 transition-transform duration-500 ease-in-out',
              leaving ? 'translate-y-0' : '-translate-y-full'
            )}
          />
          <div
            className={cn(
              'pointer-events-none absolute inset-x-0 bottom-0 h-1/2 bg-gradient-to-t from-slate-900 to-slate-950 transition-transform duration-500 ease-in-out',
              leaving ? 'translate-y-0' : 'translate-y-full'
            )}
          />
          <div
            className={cn(
              'pointer-events-none absolute inset-x-0 top-1/2 h-px -translate-y-1/2 bg-gradient-to-r from-transparent via-sky-400 to-transparent shadow-[0_0_24px_3px_rgba(56,189,248,0.55)] transition-opacity duration-300',
              leaving ? 'opacity-100' : 'opacity-0'
            )}
          />
        </div>
      )}

      {!planesAbiertos && (
        <button
          type="button"
          onClick={() => setPlanesAbiertos(true)}
          className="planes-flotante group fixed bottom-5 right-5 z-[120] inline-flex items-center gap-2 overflow-hidden rounded-full bg-gradient-to-r from-blue-600 via-blue-500 to-blue-600 px-4 py-3 text-sm font-bold text-white ring-1 ring-white/25 transition hover:-translate-y-1 hover:brightness-110 focus:outline-none focus-visible:ring-2 focus-visible:ring-blue-300 active:scale-95 sm:bottom-7 sm:right-7 sm:px-5"
          aria-label="Ver planes del sistema"
        >
          <span aria-hidden className="planes-flotante__shine" />
          <Sparkles size={18} className="planes-flotante__icon relative z-10" />
          <span className="relative z-10 hidden sm:inline">Ver planes</span>
          <span className="relative z-10 sm:hidden">Planes</span>
        </button>
      )}

      {planesAbiertos && (
        <div
          className="fixed inset-0 z-[130] flex items-end justify-center bg-slate-950/70 p-0 backdrop-blur-sm sm:items-center sm:p-6"
          onClick={() => setPlanesAbiertos(false)}
        >
          <div
            role="dialog"
            aria-modal="true"
            aria-label="Planes del sistema"
            onClick={(event) => event.stopPropagation()}
            className="relative max-h-[92dvh] w-full max-w-5xl overflow-y-auto rounded-t-3xl border border-slate-200 bg-white shadow-2xl dark:border-slate-700 dark:bg-slate-900 sm:rounded-3xl"
          >
            <div className="sticky top-0 z-10 flex items-start justify-between gap-4 border-b border-slate-200 bg-white/95 p-5 backdrop-blur dark:border-slate-700 dark:bg-slate-900/95 sm:p-6">
              <div>
                <p className="text-[11px] font-bold uppercase tracking-[0.18em] text-blue-600 dark:text-blue-400">
                  Planes SIGTM
                </p>
                <h2 className="mt-1 text-xl font-extrabold text-slate-900 dark:text-white sm:text-2xl">
                  Elige el plan para tu taller
                </h2>
                <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">
                  Facturación mensual en soles. Ambos planes incluyen las funciones principales del sistema.
                </p>
              </div>
              <button
                type="button"
                onClick={() => setPlanesAbiertos(false)}
                className="rounded-xl border border-slate-200 p-2 text-slate-500 transition hover:bg-slate-100 hover:text-slate-700 dark:border-slate-700 dark:hover:bg-slate-800 dark:hover:text-slate-200"
                aria-label="Cerrar planes"
              >
                <X size={18} />
              </button>
            </div>

            <div className="grid gap-4 p-4 sm:p-6 md:grid-cols-2 lg:grid-cols-3">
              {PLANES.map((plan) => (
                <article
                  key={plan.nombre}
                  className={cn(
                    'relative flex flex-col rounded-2xl border p-5 sm:p-6',
                    plan.destacado
                      ? 'border-blue-500 bg-blue-50/40 ring-2 ring-blue-500/20 dark:border-blue-400 dark:bg-blue-500/10'
                      : 'border-slate-200 bg-white dark:border-slate-700 dark:bg-slate-900'
                  )}
                >
                  {plan.destacado && (
                    <span className="absolute -top-3 left-5 rounded-full bg-blue-600 px-3 py-1 text-[11px] font-bold uppercase tracking-wide text-white shadow">
                      Recomendado
                    </span>
                  )}
                  <h3 className="text-lg font-bold text-slate-900 dark:text-white">{plan.nombre}</h3>
                  <div className="mt-3 flex items-baseline gap-1">
                    <span className="text-3xl font-extrabold tracking-tight text-slate-900 dark:text-white">
                      S/ {plan.precio}
                    </span>
                    <span className="text-sm text-slate-400">/ mes</span>
                  </div>
                  <p className="mt-1 flex items-center gap-1.5 text-xs font-semibold text-blue-700 dark:text-blue-300">
                    <Users size={14} /> {plan.usuarios}
                  </p>

                  <ul className="mt-4 flex-1 space-y-2">
                    {[...CARACTERISTICAS_PLAN, ...plan.extras].map((feature) => (
                      <li key={feature} className="flex items-start gap-2 text-xs text-slate-600 dark:text-slate-300">
                        <CheckCircle2 size={14} className="mt-0.5 shrink-0 text-emerald-500" />
                        {feature}
                      </li>
                    ))}
                  </ul>

                  <button
                    type="button"
                    onClick={() => {
                      setDemo((actual) => ({ ...actual, plan: plan.nombre }));
                      requestAnimationFrame(() => {
                        document.getElementById('demo-form')?.scrollIntoView({
                          behavior: 'smooth',
                          block: 'center',
                        });
                        document.getElementById('demo-nombre')?.focus();
                      });
                    }}
                    className="mt-5 inline-flex w-full items-center justify-center gap-2 rounded-xl bg-blue-600 px-4 py-3 text-sm font-bold text-white shadow-lg shadow-blue-600/25 transition hover:bg-blue-500"
                  >
                    Quiero este plan <ArrowRight size={16} />
                  </button>
                </article>
              ))}

              <article
                id="demo-form"
                className="flex flex-col rounded-2xl border border-blue-200 bg-blue-50/40 p-5 dark:border-blue-500/30 dark:bg-blue-500/10 sm:p-6 md:col-span-2 lg:col-span-1"
              >
                <h3 className="text-lg font-bold text-slate-900 dark:text-white">
                  Solicita una Demo Gratuita
                </h3>
                <p className="mt-1 text-xs leading-relaxed text-slate-500 dark:text-slate-400">
                  Déjanos tus datos y te mostraremos cómo el sistema se adapta a tu taller en una reunión de 15 minutos.
                </p>

                {demoEnviado ? (
                  <div className="mt-4 flex flex-1 flex-col items-center justify-center rounded-xl bg-emerald-50 p-6 text-center dark:bg-emerald-500/10">
                    <CheckCircle2 size={34} className="text-emerald-500" />
                    <p className="mt-3 text-sm font-bold text-emerald-800 dark:text-emerald-200">
                      ¡Solicitud enviada!
                    </p>
                    <p className="mt-1 text-xs text-emerald-700 dark:text-emerald-300">
                      El equipo comercial te contactará por WhatsApp para coordinar la demo.
                    </p>
                    <a
                      href={`https://wa.me/${WHATSAPP_VENTAS}?text=${encodeURIComponent(
                        `Hola ${demo.nombre || ''}, recibimos tu solicitud para ${demo.taller || 'tu taller'}. ¿Cuándo te queda bien la demo de 15 minutos?`
                      )}`}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="mt-4 inline-flex items-center justify-center gap-2 rounded-xl bg-emerald-600 px-4 py-2.5 text-xs font-bold text-white shadow-sm transition hover:bg-emerald-500"
                    >
                      <MessageCircle size={15} /> Abrir WhatsApp
                    </a>
                    <button
                      type="button"
                      onClick={() => {
                        setDemoEnviado(false);
                        setDemo({ nombre: '', taller: '', whatsapp: '', email: '', plan: '', mensaje: '' });
                      }}
                      className="mt-3 text-xs font-bold text-emerald-700 underline-offset-2 hover:underline dark:text-emerald-300"
                    >
                      Enviar otra solicitud
                    </button>
                  </div>
                ) : (
                  <form onSubmit={enviarDemo} className="mt-4 flex flex-1 flex-col gap-4">
                    <CampoFormulario label="Nombre del Dueño/Encargado" required>
                      <input
                        id="demo-nombre"
                        name="nombre"
                        required
                        value={demo.nombre}
                        onChange={(e) => setDemo((actual) => ({ ...actual, nombre: e.target.value }))}
                        placeholder="Ej. Juan Pérez"
                        className={estiloCampo}
                        autoComplete="name"
                        maxLength={120}
                        {...propsErrorDemo}
                      />
                    </CampoFormulario>
                    <CampoFormulario label="Nombre del Taller" required>
                      <input
                        id="demo-taller"
                        name="taller"
                        required
                        value={demo.taller}
                        onChange={(e) => setDemo((actual) => ({ ...actual, taller: e.target.value }))}
                        placeholder="Ej. Taller Los Mecánicos"
                        className={estiloCampo}
                        autoComplete="organization"
                        maxLength={120}
                        {...propsErrorDemo}
                      />
                    </CampoFormulario>
                    <CampoFormulario label="Número de WhatsApp" required>
                      <input
                        id="demo-whatsapp"
                        name="whatsapp"
                        required
                        type="tel"
                        value={demo.whatsapp}
                        onChange={(e) => setDemo((actual) => ({ ...actual, whatsapp: e.target.value }))}
                        placeholder="Ej. 999 888 777"
                        className={estiloCampo}
                        autoComplete="tel"
                        maxLength={20}
                        {...propsErrorDemo}
                      />
                    </CampoFormulario>
                    <CampoFormulario label="Correo Electrónico" required>
                      <input
                        id="demo-email"
                        name="email"
                        required
                        type="email"
                        value={demo.email}
                        onChange={(e) => setDemo((actual) => ({ ...actual, email: e.target.value }))}
                        placeholder="tucorreo@ejemplo.com"
                        className={estiloCampo}
                        autoComplete="email"
                        maxLength={150}
                        {...propsErrorDemo}
                      />
                    </CampoFormulario>
                    <CampoFormulario label="Plan de interés">
                      <select
                        id="demo-plan"
                        name="plan"
                        value={demo.plan}
                        onChange={(e) => setDemo((actual) => ({ ...actual, plan: e.target.value }))}
                        className={estiloCampo}
                        aria-describedby={demoError ? 'demo-error' : undefined}
                        aria-invalid={demoError ? true : undefined}
                      >
                        <option value="">Aún no lo sé / quiero asesoría</option>
                        {PLANES.map((plan) => (
                          <option key={plan.nombre} value={plan.nombre}>
                            {plan.nombre} — S/ {plan.precio}/mes
                          </option>
                        ))}
                      </select>
                    </CampoFormulario>

                    {demoError && (
                      <p
                        id="demo-error"
                        role="alert"
                        className="flex items-start gap-2 rounded-lg bg-red-50 px-3 py-2 text-[11px] font-medium text-red-700 dark:bg-red-500/10 dark:text-red-300"
                      >
                        <AlertCircle size={13} className="mt-0.5 shrink-0" aria-hidden="true" />
                        {demoError}
                      </p>
                    )}

                    <button
                      type="submit"
                      disabled={demoEnviando}
                      className="mt-auto inline-flex w-full items-center justify-center gap-2 rounded-xl bg-blue-600 px-4 py-3 text-sm font-bold text-white shadow-lg shadow-blue-600/25 transition hover:bg-blue-500 disabled:cursor-not-allowed disabled:opacity-60"
                    >
                      <Send size={15} aria-hidden="true" />
                      {demoEnviando ? 'Enviando...' : 'Solicitar Demostración'}
                    </button>
                  </form>
                )}
              </article>
            </div>

            <div className="flex flex-col items-center justify-between gap-2 border-t border-slate-200 p-5 dark:border-slate-700 sm:flex-row sm:px-6">
              <p className="text-xs text-slate-500 dark:text-slate-400">
                ¿Ya tienes una cuenta? Usa el formulario de inicio de sesión.
              </p>
              <button
                type="button"
                onClick={() => setPlanesAbiertos(false)}
                className="text-xs font-bold text-blue-600 hover:text-blue-700 dark:text-blue-400"
              >
                Volver al login
              </button>
            </div>
          </div>
        </div>
      )}

      <RegistroUsuario
        key={registroAbierto ? 'registro-abierto' : 'registro-cerrado'}
        open={registroAbierto}
        onClose={() => setRegistroAbierto(false)}
      />
    </div>
  );
}
