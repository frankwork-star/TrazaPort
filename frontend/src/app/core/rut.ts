import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

/** Mismo algoritmo que el backend (módulo 11, serie 2..7 de derecha a izquierda). */
export function calcularDv(cuerpo: string): string {
  let suma = 0;
  let factor = 2;
  for (let i = cuerpo.length - 1; i >= 0; i--) {
    suma += Number(cuerpo[i]) * factor;
    factor = factor === 7 ? 2 : factor + 1;
  }
  const r = 11 - (suma % 11);
  return r === 11 ? '0' : r === 10 ? 'K' : String(r);
}

/** Devuelve "12345678-5" o null si el RUT no es válido. Acepta puntos, espacios y guion opcional. */
export function normalizarRut(entrada: string): string | null {
  const limpio = (entrada ?? '').replace(/[.\s-]/g, '').toUpperCase();
  if (!/^\d{7,8}[0-9K]$/.test(limpio)) return null;
  const cuerpo = limpio.slice(0, -1);
  const dv = limpio.slice(-1);
  return calcularDv(cuerpo) === dv ? `${cuerpo}-${dv}` : null;
}

export function rutValidator(): ValidatorFn {
  return (control: AbstractControl): ValidationErrors | null => {
    const valor = String(control.value ?? '').trim();
    return valor === '' || normalizarRut(valor) !== null ? null : { rut: true };
  };
}
