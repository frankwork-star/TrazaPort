import { normalizarEntrada } from './input-codigo';

describe('normalizarEntrada', () => {
  it('quita espacios y pasa a mayúsculas, conservando guiones', () => {
    expect(normalizarEntrada(' abcd-2345 \n')).toBe('ABCD-2345');
    expect(normalizarEntrada('a b c d 2 3 4 5')).toBe('ABCD2345');
  });
});
