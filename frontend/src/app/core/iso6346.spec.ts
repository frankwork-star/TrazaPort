import { calcularDvContenedor, normalizarContenedor, valorLetra } from './iso6346';

describe('Contenedor ISO 6346', () => {
  it('acepta números válidos', () => {
    for (const n of ['CSQU3054383', 'MSKU9070051', 'TEMU6502275']) {
      expect(normalizarContenedor(n)).toBe(n);
    }
  });

  it('normaliza minúsculas, espacios y guiones', () => {
    expect(normalizarContenedor('csqu 305438-3')).toBe('CSQU3054383');
  });

  it('rechaza dígito errado y formatos inválidos', () => {
    for (const n of ['CSQU3054384', 'MSKU9070050', 'CSQU305438', '1234U3054383', '']) {
      expect(normalizarContenedor(n)).toBeNull();
    }
  });

  it('salta los múltiplos de 11 en el valor de las letras', () => {
    expect(valorLetra('A')).toBe(10);
    expect(valorLetra('B')).toBe(12);
    expect(valorLetra('L')).toBe(23);
    expect(valorLetra('Z')).toBe(38);
    expect(calcularDvContenedor('CSQU305438')).toBe(3);
  });
});
