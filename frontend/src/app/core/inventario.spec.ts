import { textoAlerta } from './inventario.service';

describe('textoAlerta', () => {
  it('muestra "Plazo vencido" si venció', () => {
    expect(textoAlerta({ vencida: true, nivelAlerta: 85, diasEnDeposito: 95 })).toBe('Plazo vencido');
  });
  it('muestra el día y el umbral alcanzado', () => {
    expect(textoAlerta({ vencida: false, nivelAlerta: 60, diasEnDeposito: 61 })).toBe('Día 61 (alerta 60)');
  });
  it('no muestra nada antes del primer umbral', () => {
    expect(textoAlerta({ vencida: false, nivelAlerta: 0, diasEnDeposito: 10 })).toBe('');
  });
});
