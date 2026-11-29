/** Textos legibles para estados (el significado no depende solo del color). */
export const ETIQUETA_ESTADO: Record<string, string> = {
  PENDIENTE_DESTINACION: 'Pendiente de destinación',
  LIBERADO: 'Liberado',
  RETENIDO: 'Retenido',
  ESPERADO: 'Esperado',
  RECIBIDO: 'Recibido',
  DESCONSOLIDADO: 'Desconsolidado',
  DESPACHADO: 'Despachado',
  LIBERADA: 'Liberada',
  RETENIDA: 'Retenida',
  SOBRANTE_SIN_DOCUMENTO: 'Sobrante sin documento',
  ALMACENADA: 'Almacenada',
  EN_INSPECCION: 'En inspección',
  PREPARADA: 'Preparada',
  CONFORME: 'Conforme',
  CON_OBSERVACIONES: 'Con observaciones',
  EN_LINEA: 'En línea',
  DIFERIDO: 'Diferido',
  SIN_DANOS: 'Sin daños',
  DANADO: 'Dañada',
  VERIFICADO: 'Verificado (báscula)',
  DOCUMENTAL: 'Documental',
  FALTANTE: 'Faltante',
  SOBRANTE: 'Sobrante',
  DANO: 'Daño',
  PALLET: 'Pallet',
  CAJA: 'Caja',
  BULTO: 'Bulto',
};

export function etiquetaEstado(estado: string): string {
  return ETIQUETA_ESTADO[estado] ?? estado;
}
