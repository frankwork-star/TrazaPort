import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../environments/environment';
import { ImportacionService, motivoArchivoInvalido, PLANTILLA_CSV, resumen, TAMANO_MAXIMO_BYTES } from './importacion.service';

describe('utilidades de importación', () => {
  it('valida nombre, vacío y tamaño del archivo', () => {
    expect(motivoArchivoInvalido('manifiesto.csv', 100)).toBeNull();
    expect(motivoArchivoInvalido('MANIFIESTO.CSV', 100)).toBeNull();
    expect(motivoArchivoInvalido('manifiesto.xlsx', 100)).not.toBeNull();
    expect(motivoArchivoInvalido('manifiesto.csv', 0)).not.toBeNull();
    expect(motivoArchivoInvalido('manifiesto.csv', TAMANO_MAXIMO_BYTES + 1)).not.toBeNull();
  });

  it('resume el resultado', () => {
    expect(resumen({ filasTotal: 0, filasOk: 0, errores: [] })).toContain('no tenía filas');
    expect(resumen({ filasTotal: 3, filasOk: 3, errores: [] })).toBe('Se importaron las 3 filas.');
    const e = { fila: 3, numero: 'X', campo: null, codigo: 'C', mensaje: 'm' };
    expect(resumen({ filasTotal: 3, filasOk: 2, errores: [e] })).toContain('2 de 3');
  });

  it('la plantilla trae el encabezado y un MASTER antes de su HOUSE', () => {
    const lineas = PLANTILLA_CSV.replace('﻿', '').split('\r\n');
    expect(lineas[0]).toContain('numero;tipo;numeroPadre;rutCliente');
    expect(lineas[1]).toContain(';MASTER;');
    expect(lineas[2]).toContain(';HOUSE;');
  });
});

describe('ImportacionService', () => {
  it('sube el archivo como multipart en el campo «archivo»', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    const http = TestBed.inject(HttpTestingController);
    const s = TestBed.inject(ImportacionService);

    const archivo = new File(['numero;tipo\r\n'], 'm.csv', { type: 'text/csv' });
    s.importar(archivo).subscribe();
    const req = http.expectOne(`${environment.apiBaseUrl}/documentos/importar`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body instanceof FormData).toBe(true);
    expect((req.request.body as FormData).get('archivo')).toBeTruthy();
    req.flush({ filasTotal: 0, filasOk: 0, errores: [] });
  });
});
