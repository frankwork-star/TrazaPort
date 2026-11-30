import { ACCION_MOTIVO, TITULO_MOTIVO } from './despachos.service';

describe('motivos de bloqueo', () => {
  it('cada regla de bloqueo tiene título y acción sugerida', () => {
    const reglas = [
      'RN_DESPACHO_CLIENTE',
      'RN_DESPACHO_ESTADO',
      'RN_DESPACHO_RETENIDA',
      'RN_DESPACHO_SIN_AUTORIZACION',
      'RN_DESPACHO_CANTIDAD',
    ];
    for (const r of reglas) {
      expect(TITULO_MOTIVO[r]).toBeTruthy();
      expect(ACCION_MOTIVO[r]).toBeTruthy();
    }
  });
});
