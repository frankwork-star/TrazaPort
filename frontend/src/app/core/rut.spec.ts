import { calcularDv, normalizarRut } from './rut';

describe('RUT (módulo 11)', () => {
  it('normaliza puntos, guion y minúsculas', () => {
    expect(normalizarRut('12.345.678-5')).toBe('12345678-5');
    expect(normalizarRut('123456785')).toBe('12345678-5');
    expect(normalizarRut(' 76.086.428-5 ')).toBe('76086428-5');
  });

  it('calcula dígito K y cero', () => {
    expect(calcularDv('10000013')).toBe('K');
    expect(calcularDv('10000004')).toBe('0');
    expect(normalizarRut('10.000.013-k')).toBe('10000013-K');
  });

  it('rechaza dígito verificador incorrecto y formatos raros', () => {
    expect(normalizarRut('12345678-4')).toBeNull();
    expect(normalizarRut('1234-5')).toBeNull();
    expect(normalizarRut('abc')).toBeNull();
    expect(normalizarRut('')).toBeNull();
  });
});
