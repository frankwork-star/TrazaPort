/** Textos legibles para estados (el significado no depende solo del color). */
export const ETIQUETA_ESTADO: Record<string, string> = {
  PENDIENTE_DESTINACION: 'Pendiente de destinación',
  LIBERADO: 'Liberado',
  RETENIDO: 'Retenido',
  ESPERADO: 'Esperado',
  RECIBIDO: 'Recibido',
  DESCONSOLIDADO: 'Desconsolidado',
  DESPACHADO: 'Despachado',
};

export function etiquetaEstado(estado: string): string {
  return ETIQUETA_ESTADO[estado] ?? estado;
}
