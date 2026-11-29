import { Component, ElementRef, input, output, viewChild } from '@angular/core';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

/** Normaliza lo digitado o escaneado: sin espacios y en mayúsculas (los guiones se conservan). */
export function normalizarEntrada(valor: string): string {
  return valor.replace(/\s+/g, '').toUpperCase();
}

/**
 * Campo para lectores USB/Bluetooth que actúan como teclado: Enter envía el valor y el campo se limpia
 * y vuelve a tomar el foco. También sirve para digitar el código a mano.
 */
@Component({
  selector: 'app-input-codigo',
  imports: [MatFormFieldModule, MatInputModule],
  template: `
    <mat-form-field appearance="outline" class="campo">
      <mat-label>{{ etiqueta() }}</mat-label>
      <input
        #caja
        matInput
        autocomplete="off"
        autocapitalize="characters"
        spellcheck="false"
        [placeholder]="placeholder()"
        [disabled]="deshabilitado()"
        (keydown.enter)="enviar($event)"
      />
      <mat-hint>Enter para enviar</mat-hint>
    </mat-form-field>
  `,
  styles: `.campo { width: 100%; max-width: 420px; } input { font-family: ui-monospace, monospace; letter-spacing: .06em; }`,
})
export class InputCodigo {
  readonly etiqueta = input('Código');
  readonly placeholder = input('XXXX-XXXX');
  readonly deshabilitado = input(false);
  readonly enviado = output<string>();

  private readonly caja = viewChild.required<ElementRef<HTMLInputElement>>('caja');

  enfocar(): void {
    queueMicrotask(() => this.caja().nativeElement.focus());
  }

  /** Pone un valor sin enviarlo (por ejemplo, un código que llegó por la URL). */
  poner(valor: string): void {
    this.caja().nativeElement.value = valor;
  }

  protected enviar(evento: Event): void {
    evento.preventDefault();
    const el = this.caja().nativeElement;
    const valor = normalizarEntrada(el.value);
    if (valor.length === 0) {
      return;
    }
    el.value = '';
    this.enviado.emit(valor);
  }
}
