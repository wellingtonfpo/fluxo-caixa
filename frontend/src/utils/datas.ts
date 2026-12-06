export const DIAS_JANELA_EDICAO = 30;
export const DATA_MINIMA = '2000-01-01';

function doisDigitos(n: number): string {
  return String(n).padStart(2, '0');
}

/** Data de hoje no fuso do navegador, no formato yyyy-MM-dd. */
export function hojeIso(agora: Date = new Date()): string {
  return `${agora.getFullYear()}-${doisDigitos(agora.getMonth() + 1)}-${doisDigitos(agora.getDate())}`;
}

/** Quantidade de dias de `inicio` até `fim` (positivo quando `fim` é posterior). */
export function diasEntre(inicio: string, fim: string): number {
  const [a1, m1, d1] = inicio.split('-').map(Number);
  const [a2, m2, d2] = fim.split('-').map(Number);
  const milissegundosPorDia = 24 * 60 * 60 * 1000;
  return Math.round((Date.UTC(a2, m2 - 1, d2) - Date.UTC(a1, m1 - 1, d1)) / milissegundosPorDia);
}

/** RN-05: lançamentos com data de mais de 30 dias atrás não podem ser alterados nem excluídos. */
export function lancamentoFechado(dataIso: string, hoje: string = hojeIso()): boolean {
  return diasEntre(dataIso, hoje) > DIAS_JANELA_EDICAO;
}
