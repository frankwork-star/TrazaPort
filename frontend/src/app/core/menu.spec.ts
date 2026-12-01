import { ETIQUETA_ROL, MENU, menuVisible } from './menu';
import { ROLES, Rol } from './models';

const para = (rol: Rol) => menuVisible((...roles: Rol[]) => roles.length === 0 || roles.includes(rol));
const rutas = (rol: Rol) => para(rol).flatMap((g) => g.items.map((i) => i.ruta));

describe('menú', () => {
  it('no repite rutas', () => {
    expect(new Set(MENU.map((i) => i.ruta)).size).toBe(MENU.length);
  });

  it('el administrador ve los cuatro grupos', () => {
    expect(para('ADMIN').map((g) => g.nombre)).toEqual(['Operación', 'Documentación', 'Control', 'Administración']);
  });

  it('el cliente solo ve despachos', () => {
    expect(rutas('CLIENTE')).toEqual(['/despachos']);
    expect(para('CLIENTE').map((g) => g.nombre)).toEqual(['Operación']);
  });

  it('portería ve ingresos, documentos y contenedores', () => {
    expect(rutas('PORTERIA')).toEqual(['/ingresos', '/documentos', '/contenedores']);
  });

  it('solo el encargado documental importa manifiestos', () => {
    expect(rutas('ENCARGADO_DOCUMENTAL')).toContain('/importar-manifiesto');
    for (const rol of ROLES.filter((r) => r !== 'ENCARGADO_DOCUMENTAL')) {
      expect(rutas(rol)).not.toContain('/importar-manifiesto');
    }
  });

  it('solo el operador mueve y desconsolida', () => {
    expect(rutas('OPERADOR')).toEqual(expect.arrayContaining(['/movimientos', '/desconsolidacion']));
    expect(rutas('JEFE_OPERACIONES')).not.toContain('/movimientos');
  });

  it('cada rol tiene una etiqueta legible', () => {
    for (const rol of ROLES) {
      expect(ETIQUETA_ROL[rol].length).toBeGreaterThan(0);
    }
  });
});
