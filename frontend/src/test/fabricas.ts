import type { Lancamento, Resumo } from '../api/tipos';

let proximoId = 1;

/** Cria um lançamento fake; qualquer campo pode ser sobrescrito. */
export function umLancamento(dados: Partial<Lancamento> = {}): Lancamento {
  return {
    id: proximoId++,
    descricao: 'Salário de dezembro',
    valor: 3500,
    tipo: 'ENTRADA',
    categoria: 'SALARIO',
    data: '2026-12-05',
    criadoEm: '2026-12-06T17:40:12Z',
    ...dados,
  };
}

/** Cria um resumo fake zerado; qualquer campo pode ser sobrescrito. */
export function umResumo(dados: Partial<Resumo> = {}): Resumo {
  return { totalEntradas: 0, totalSaidas: 0, saldo: 0, porCategoria: [], ...dados };
}
