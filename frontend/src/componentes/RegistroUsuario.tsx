import { useMemo, useState } from 'react';
import type { FormEvent } from 'react';
import {
  AlertCircle,
  Boxes,
  Check,
  ClipboardList,
  Eye,
  EyeOff,
  ShieldCheck,
  UserPlus,
  Wrench,
  X,
} from 'lucide-react';
import Modal from './interfaz/Modal';
import { CampoFormulario, estiloCampo } from './interfaz/Formulario';
import { registrarCuenta } from '../servicios/autenticacionServicio';
import type { RegistroUsuarioResult } from '../servicios/autenticacionServicio';
import { cn } from '../lib/utilidades';

interface RegistroUsuarioProps {
  open: boolean;
  onClose: () => void;
}

interface FormularioRegistro {
  name: string;
  lastName: string;
  username: string;
  email: string;
  phone: string;
  roleName: string;
  password: string;
  confirm: string;
}

const FORMULARIO_INICIAL: FormularioRegistro = {
  name: '',
  lastName: '',
  username: '',
  email: '',
  phone: '',
  roleName: '',
  password: '',
  confirm: '',
};

const ROLES = [
  {
    value: 'ROLE_MECHANIC',
    label: 'Mecánico',
    description: 'Mi trabajo y estados de sus tareas',
    icon: Wrench,
  },
  {
    value: 'ROLE_STOREKEEPER',
    label: 'Almacenero',
    description: 'Inventario, movimientos y recepciones',
    icon: Boxes,
  },
  {
    value: 'ROLE_RECEPTIONIST',
    label: 'Recepcionista',
    description: 'Clientes, citas, recepción y órdenes',
    icon: ClipboardList,
  },
] as const;

const REGLAS = [
  { id: 'length', label: 'Al menos 12 caracteres', test: (valor: string) => valor.length >= 12 },
  { id: 'upper', label: 'Una letra mayúscula', test: (valor: string) => /[A-Z]/.test(valor) },
  { id: 'lower', label: 'Una letra minúscula', test: (valor: string) => /[a-z]/.test(valor) },
  { id: 'digit', label: 'Un número', test: (valor: string) => /\d/.test(valor) },
  { id: 'symbol', label: 'Un símbolo (!, @, #, …)', test: (valor: string) => /[^A-Za-z0-9]/.test(valor) },
] as const;

/**
 * Modal de autoregistro disponible desde el inicio de sesión.
 *
 * <p>Solo permite solicitar los roles operativos. La cuenta se crea inactiva:
 * el usuario confirma su correo y luego un administrador la aprueba y activa.
 * Los administradores y gerentes reciben una notificación interna.</p>
 */
export default function RegistroUsuario({ open, onClose }: RegistroUsuarioProps) {
  const [formulario, setFormulario] = useState<FormularioRegistro>(FORMULARIO_INICIAL);
  const [mostrarPassword, setMostrarPassword] = useState(false);
  const [intentado, setIntentado] = useState(false);
  const [error, setError] = useState('');
  const [enviando, setEnviando] = useState(false);
  const [resultado, setResultado] = useState<RegistroUsuarioResult | null>(null);

  const reglas = useMemo(
    () => REGLAS.map((regla) => ({ ...regla, cumple: regla.test(formulario.password) })),
    [formulario.password]
  );
  const passwordValida = reglas.every((regla) => regla.cumple);
  const confirmacionValida =
    formulario.confirm.length > 0 && formulario.confirm === formulario.password;
  const errorConfirmacion = formulario.confirm.length > 0 && !confirmacionValida;
  const errorRol = intentado && !formulario.roleName;

  const propsConfirmacion = errorConfirmacion
    ? { 'aria-invalid': true as const, 'aria-describedby': 'registro-confirm-error' }
    : {};
  const propsRol = errorRol ? { 'aria-describedby': 'registro-rol-error' } : {};

  if (!open) return null;

  const actualizar = (campo: keyof FormularioRegistro, valor: string) => {
    setFormulario((actual) => ({ ...actual, [campo]: valor }));
  };

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setIntentado(true);
    setError('');

    if (!formulario.roleName) {
      setError('Selecciona el rol con el que deseas registrarte.');
      return;
    }
    if (!passwordValida) {
      setError('La contraseña debe cumplir todos los requisitos de seguridad.');
      return;
    }
    if (!confirmacionValida) {
      setError('Las contraseñas no coinciden.');
      return;
    }

    setEnviando(true);
    try {
      const data = await registrarCuenta({
        name: formulario.name.trim(),
        lastName: formulario.lastName.trim(),
        username: formulario.username.trim(),
        email: formulario.email.trim(),
        phone: formulario.phone.trim() || undefined,
        password: formulario.password,
        roleName: formulario.roleName,
      });
      setResultado(data);
    } catch (err) {
      const mensaje =
        (err as { response?: { data?: { message?: string } } })?.response?.data?.message
        || 'No se pudo crear la cuenta. Inténtalo de nuevo en unos minutos.';
      setError(mensaje);
    } finally {
      setEnviando(false);
    }
  };

  if (resultado) {
    return (
      <Modal
        title="Solicitud enviada"
        description="Tu cuenta fue creada y está pendiente de aprobación."
        icon={ShieldCheck}
        size="md"
        onClose={onClose}
      >
        <div className="space-y-5 text-center">
          <div className="mx-auto flex h-16 w-16 items-center justify-center rounded-full bg-emerald-50 text-emerald-600 dark:bg-emerald-500/15 dark:text-emerald-400">
            <ShieldCheck size={30} />
          </div>
          <div>
            <h3 className="text-base font-bold text-slate-900 dark:text-white">
              Tu cuenta está pendiente de aprobación
            </h3>
            <p className="mt-2 text-sm leading-relaxed text-slate-600 dark:text-slate-400">
              Enviamos un enlace de verificación a{' '}
              <span className="font-semibold text-slate-800 dark:text-slate-200">
                {resultado.email}
              </span>
              . Confirma tu correo y espera a que un administrador active tu cuenta.
            </p>
          </div>
          <div
            className={cn(
              'rounded-xl border p-3.5 text-left text-xs leading-relaxed',
              resultado.correoEnviado
                ? 'border-emerald-200 bg-emerald-50 text-emerald-800 dark:border-emerald-500/30 dark:bg-emerald-500/10 dark:text-emerald-300'
                : 'border-amber-200 bg-amber-50 text-amber-800 dark:border-amber-500/30 dark:bg-amber-500/10 dark:text-amber-300'
            )}
          >
            {resultado.message}
          </div>
          <p className="text-xs leading-relaxed text-slate-400 dark:text-slate-500">
            Un administrador o gerente recibió la notificación de tu registro. Podrás iniciar sesión
            cuando tu cuenta sea activada.
          </p>
          <button
            type="button"
            onClick={onClose}
            className="w-full rounded-xl bg-gradient-to-r from-blue-600 to-blue-500 px-4 py-3 text-sm font-semibold text-white shadow-lg shadow-blue-600/25 transition hover:from-blue-500 hover:to-blue-500"
          >
            Volver al inicio de sesión
          </button>
        </div>
      </Modal>
    );
  }

  return (
    <Modal
      title="Crear cuenta"
      description="Regístrate como mecánico, almacenero o recepcionista. Confirma tu correo y espera la aprobación de un administrador."
      icon={UserPlus}
      size="lg"
      onClose={onClose}
    >
      <form onSubmit={handleSubmit} className="space-y-5" noValidate>
        <div className="grid gap-4 sm:grid-cols-2">
          <CampoFormulario label="Nombres" required>
            <input
              id="registro-name"
              name="name"
              type="text"
              value={formulario.name}
              onChange={(event) => actualizar('name', event.target.value)}
              className={estiloCampo}
              autoComplete="given-name"
              maxLength={100}
              required
            />
          </CampoFormulario>
          <CampoFormulario label="Apellidos" required>
            <input
              id="registro-lastname"
              name="lastName"
              type="text"
              value={formulario.lastName}
              onChange={(event) => actualizar('lastName', event.target.value)}
              className={estiloCampo}
              autoComplete="family-name"
              maxLength={100}
              required
            />
          </CampoFormulario>
          <CampoFormulario
            label="Usuario"
            required
            hint="Entre 3 y 30 caracteres: letras, números, punto, guion o guion bajo."
          >
            <input
              id="registro-username"
              name="username"
              type="text"
              value={formulario.username}
              onChange={(event) => actualizar('username', event.target.value)}
              className={estiloCampo}
              autoComplete="username"
              minLength={3}
              maxLength={30}
              pattern="[A-Za-z0-9._-]{3,30}"
              title="Entre 3 y 30 caracteres: letras, números, punto, guion o guion bajo"
              required
            />
          </CampoFormulario>
          <CampoFormulario label="Correo electrónico" required>
            <input
              id="registro-email"
              name="email"
              type="email"
              value={formulario.email}
              onChange={(event) => actualizar('email', event.target.value)}
              className={estiloCampo}
              autoComplete="email"
              maxLength={150}
              required
            />
          </CampoFormulario>
        </div>

        <CampoFormulario label="Teléfono" hint="Opcional. Puedes agregarlo más tarde.">
          <input
            id="registro-phone"
            name="phone"
            type="tel"
            value={formulario.phone}
            onChange={(event) => actualizar('phone', event.target.value)}
            className={estiloCampo}
            autoComplete="tel"
            maxLength={20}
            placeholder="999 888 777"
          />
        </CampoFormulario>

        <fieldset {...propsRol}>
          <legend className="mb-2 block text-sm font-semibold text-slate-700 dark:text-slate-200">
            Rol solicitado <span className="text-red-500" aria-hidden="true">*</span>
          </legend>
          <div className="grid gap-3 sm:grid-cols-3">
            {ROLES.map((rol) => {
              const Icono = rol.icon;
              const activo = formulario.roleName === rol.value;
              return (
                <button
                  key={rol.value}
                  type="button"
                  onClick={() => actualizar('roleName', rol.value)}
                  aria-pressed={activo}
                  className={cn(
                    'flex items-start gap-2.5 rounded-xl border p-3 text-left transition focus:outline-none focus-visible:ring-4 focus-visible:ring-blue-500/20',
                    activo
                      ? 'border-blue-500 bg-blue-50 ring-2 ring-blue-500/20 dark:border-blue-400 dark:bg-blue-500/10'
                      : 'border-slate-200 bg-white hover:border-slate-300 dark:border-slate-700 dark:bg-slate-950 dark:hover:border-slate-600',
                    errorRol && 'border-red-300 dark:border-red-500/50'
                  )}
                >
                  <span
                    className={cn(
                      'mt-0.5 flex h-8 w-8 shrink-0 items-center justify-center rounded-lg',
                      activo
                        ? 'bg-blue-600 text-white'
                        : 'bg-slate-100 text-slate-500 dark:bg-slate-800 dark:text-slate-400'
                    )}
                  >
                    <Icono size={16} aria-hidden="true" />
                  </span>
                  <span className="min-w-0">
                    <span className="block text-sm font-semibold text-slate-800 dark:text-slate-100">
                      {rol.label}
                    </span>
                    <span className="mt-0.5 block text-[11px] leading-snug text-slate-500 dark:text-slate-400">
                      {rol.description}
                    </span>
                  </span>
                </button>
              );
            })}
          </div>
          {errorRol && (
            <p
              id="registro-rol-error"
              role="alert"
              className="mt-1.5 flex items-center gap-1 text-xs font-medium text-red-600 dark:text-red-400"
            >
              <AlertCircle size={13} className="shrink-0" aria-hidden="true" />
              Selecciona un rol para continuar.
            </p>
          )}
        </fieldset>

        <div className="grid gap-4 sm:grid-cols-2">
          <div>
            <label
              htmlFor="registro-password"
              className="mb-1.5 block text-sm font-semibold text-slate-700 dark:text-slate-200"
            >
              Contraseña <span className="text-red-500" aria-hidden="true">*</span>
            </label>
            <span className="relative block">
              <input
                id="registro-password"
                name="password"
                type={mostrarPassword ? 'text' : 'password'}
                value={formulario.password}
                onChange={(event) => actualizar('password', event.target.value)}
                className={cn(estiloCampo, 'pr-11')}
                autoComplete="new-password"
                minLength={12}
                maxLength={72}
                aria-describedby="registro-password-rules"
                required
              />
              <button
                type="button"
                onClick={() => setMostrarPassword((valor) => !valor)}
                className="absolute inset-y-0 right-2 my-auto rounded-lg p-1.5 text-slate-400 transition hover:text-slate-600 dark:hover:text-slate-200"
                aria-label={mostrarPassword ? 'Ocultar contraseña' : 'Mostrar contraseña'}
              >
                {mostrarPassword ? <EyeOff size={17} /> : <Eye size={17} />}
              </button>
            </span>
          </div>
          <div>
            <label
              htmlFor="registro-confirm"
              className="mb-1.5 block text-sm font-semibold text-slate-700 dark:text-slate-200"
            >
              Confirmar contraseña <span className="text-red-500" aria-hidden="true">*</span>
            </label>
            <input
              id="registro-confirm"
              name="confirm"
              type={mostrarPassword ? 'text' : 'password'}
              value={formulario.confirm}
              onChange={(event) => actualizar('confirm', event.target.value)}
              className={cn(
                estiloCampo,
                formulario.confirm.length > 0 &&
                  (confirmacionValida
                    ? 'border-emerald-400 focus:border-emerald-500 focus:ring-emerald-500/10'
                    : 'border-red-400 focus:border-red-500 focus:ring-red-500/10')
              )}
              autoComplete="new-password"
              maxLength={72}
              required
              {...propsConfirmacion}
            />
            {errorConfirmacion && (
              <p
                id="registro-confirm-error"
                role="alert"
                className="mt-1.5 flex items-center gap-1 text-xs font-medium text-red-600 dark:text-red-400"
              >
                <AlertCircle size={13} className="shrink-0" aria-hidden="true" />
                Las contraseñas no coinciden.
              </p>
            )}
          </div>
        </div>

        <div className="rounded-xl border border-slate-200 bg-slate-50/70 p-3.5 dark:border-slate-700 dark:bg-slate-800/40">
          <p className="mb-2 flex items-center gap-1.5 text-xs font-semibold text-slate-600 dark:text-slate-300">
            <ShieldCheck size={14} aria-hidden="true" /> La contraseña debe incluir
          </p>
          <ul id="registro-password-rules" className="grid gap-1.5 sm:grid-cols-2">
            {reglas.map((regla) => (
              <li
                key={regla.id}
                className={cn(
                  'flex items-center gap-1.5 text-xs',
                  regla.cumple
                    ? 'text-emerald-700 dark:text-emerald-400'
                    : 'text-slate-500 dark:text-slate-400'
                )}
              >
                <span
                  className={cn(
                    'flex h-4 w-4 items-center justify-center rounded-full border',
                    regla.cumple
                      ? 'border-emerald-500 bg-emerald-500 text-white'
                      : 'border-slate-300 text-transparent dark:border-slate-600'
                  )}
                  aria-hidden="true"
                >
                  <Check size={10} strokeWidth={3} />
                </span>
                {regla.label}
                <span className="sr-only">{regla.cumple ? ' (cumplido)' : ' (pendiente)'}</span>
              </li>
            ))}
          </ul>
        </div>

        {error && (
          <div
            id="registro-error"
            role="alert"
            className="flex items-start gap-2.5 rounded-xl border border-red-200 bg-red-50 p-3.5 text-xs text-red-700 dark:border-red-500/30 dark:bg-red-500/10 dark:text-red-400"
          >
            <X size={15} className="mt-0.5 shrink-0" aria-hidden="true" />
            <span className="font-medium leading-relaxed">{error}</span>
          </div>
        )}

        <button
          type="submit"
          disabled={enviando}
          className="flex w-full items-center justify-center gap-2 rounded-xl bg-gradient-to-r from-blue-600 to-blue-500 px-4 py-3 text-sm font-bold text-white shadow-lg shadow-blue-600/25 transition hover:from-blue-500 hover:to-blue-500 disabled:cursor-not-allowed disabled:opacity-60"
        >
          {enviando ? (
            <>
              <svg className="h-4 w-4 animate-spin" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" />
                <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z" />
              </svg>
              Creando cuenta...
            </>
          ) : (
            <>
              <UserPlus size={16} aria-hidden="true" /> Crear cuenta
            </>
          )}
        </button>

        <p className="text-center text-[11px] leading-relaxed text-slate-400 dark:text-slate-500">
          Recibirás un correo de verificación. Hasta confirmarlo, la cuenta no podrá iniciar
          sesión. Administradores y gerentes serán notificados del nuevo registro.
        </p>
      </form>
    </Modal>
  );
}
