import type { Lancamento, LancamentoEntrada } from '../api/tipos';

export const hoje = '2026-12-09';
export const agora = new Date(2026, 11, 9, 12);

export function entrada(campos: Partial<LancamentoEntrada> = {}): LancamentoEntrada {
  return { descricao: 'Salário', valor: 100, tipo: 'ENTRADA', categoria: 'SALARIO', data: hoje, ...campos };
}

export function lancamento(campos: Partial<Lancamento> = {}): Lancamento {
  return { ...entrada({ descricao: 'Salário mensal' }), id: 1, criadoEm: '2026-12-09T12:00:00Z', ...campos };
}
