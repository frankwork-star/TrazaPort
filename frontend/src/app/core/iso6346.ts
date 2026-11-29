import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

/** Valor de cada letra: A=10, B=12, C=13… (se saltan los múltiplos de 11). Mismo algoritmo que el backend. */
export function valorLetra(letra: string): number {
  let v = 10;
  for (let c = 65; c <= 90; c++) {
    if (v % 11 === 0) v++;
    if (String.fromCharCode(c) === letra) return v;
    v++;
  }
  throw new Error(`Letra no válida: ${letra}`);
}

/** Dígito verificador esperado para las 10 primeras posiciones (4 letras + 6 dígitos). */
export function calcularDvContenedor(primeras10: string): number {
  let suma = 0;
  for (let i = 0; i < 10; i++) {
    const ch = primeras10[i];
    const valor = /[A-Z]/.test(ch) ? valorLetra(ch) : Number(ch);
    suma += valor * 2 ** i;
  }
  return (suma % 11) % 10;
}

/** Devuelve el número normalizado (ABCU1234567) o null si el formato o el dígito son inválidos. */
export function normalizarContenedor(entrada: string): string | null {
  const n = (entrada ?? '').replace(/[\s-]/g, '').toUpperCase();
  if (!/^[A-Z]{4}\d{7}$/.test(n)) return null;
  return calcularDvContenedor(n.slice(0, 10)) === Number(n[10]) ? n : null;
}

export function contenedorValidator(): ValidatorFn {
  return (control: AbstractControl): ValidationErrors | null => {
    const valor = String(control.value ?? '').trim();
    return valor === '' || normalizarContenedor(valor) !== null ? null : { contenedor: true };
  };
}
