export interface EvaluacionContrasena {
  checks: {
    length: boolean;
    upper: boolean;
    lower: boolean;
    number: boolean;
    symbol: boolean;
  };
  score: number;
  total: number;
  valid: boolean;
}

/**
 * Evalúa la política de contraseñas usada por el frontend:
 * 12 a 72 bytes, mayúscula, minúscula, número y símbolo.
 */
export function evaluarContrasena(password: string): EvaluacionContrasena {
  const bytes = new TextEncoder().encode(password).length;
  const checks = {
    length: password.length >= 12 && bytes <= 72,
    upper: /[A-Z]/.test(password),
    lower: /[a-z]/.test(password),
    number: /\d/.test(password),
    symbol: /[^A-Za-z0-9]/.test(password),
  };
  const score = Object.values(checks).filter(Boolean).length;
  return { checks, score, total: 5, valid: score === 5 };
}
