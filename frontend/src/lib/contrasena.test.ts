import { describe, expect, it } from 'vitest';
import { evaluarContrasena } from './contrasena';

describe('evaluarContrasena', () => {
  it('acepta una contraseña con todos los requisitos', () => {
    const resultado = evaluarContrasena('ClaveSegura1!');
    expect(resultado.valid).toBe(true);
    expect(resultado.score).toBe(5);
    expect(resultado.checks).toEqual({
      length: true,
      upper: true,
      lower: true,
      number: true,
      symbol: true,
    });
  });

  it('marca los requisitos que faltan', () => {
    const resultado = evaluarContrasena('clave1');
    expect(resultado.valid).toBe(false);
    expect(resultado.checks.length).toBe(false);
    expect(resultado.checks.upper).toBe(false);
    expect(resultado.checks.lower).toBe(true);
    expect(resultado.checks.number).toBe(true);
    expect(resultado.checks.symbol).toBe(false);
  });

  it('no acepta una contraseña sin símbolo', () => {
    const resultado = evaluarContrasena('ClaveSegura1');
    expect(resultado.valid).toBe(false);
    expect(resultado.score).toBe(4);
    expect(resultado.checks.symbol).toBe(false);
  });

  it('rechaza contraseñas de más de 72 bytes', () => {
    const resultado = evaluarContrasena('A1!' + 'a'.repeat(70));
    expect(resultado.checks.length).toBe(false);
    expect(resultado.valid).toBe(false);
  });
});
