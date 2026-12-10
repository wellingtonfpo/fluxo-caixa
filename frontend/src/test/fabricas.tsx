import type { Lancamento, LancamentoEntrada, Pagina, Resumo } from '../api/tipos';
import type { ValoresFormulario } from '../utils/validacao';

/** "Hoje" fixo usado pelos testes: 10/12/2026, meio-dia no fuso local. */
export const HOJE = '2026-12-10';
export const AGORA = new Date(2026, 11, 10, 12, 0, 0);

let proximoId = 1000;

/** Builder de lançamento: valores padrão válidos, sobrescreva só o que importa ao teste. */
export function umLancamento(dados: Partial<Lancamento> = {}): Lancamento {
  proximoId += 1;
  return {
    id: proximoId,
    descricao: 'Salário de dezembro',
    valor: 3500,
    tipo: 'ENTRADA',
    categoria: 'SALARIO',
    data: HOJE,
    criadoEm: '2026-12-10T15:00:00Z',
    ...dados,
  };
}

export function umaEntrada(dados: Partial<LancamentoEntrada> = {}): LancamentoEntrada {
  return {
    descricao: 'Salário de dezembro',
    valor: 3500,
    tipo: 'ENTRADA',
    categoria: 'SALARIO',
    data: HOJE,
    ...dados,
  };
}

export function valoresValidos(dados: Partial<ValoresFormulario> = {}): ValoresFormulario {
  return {
    descricao: 'Salário de dezembro',
    valor: '3500,00',
    tipo: 'ENTRADA',
    categoria: 'SALARIO',
    data: HOJE,
    ...dados,
  };
}

export function umaPagina(conteudo: Lancamento[], dados: Partial<Pagina<Lancamento>> = {}): Pagina<Lancamento> {
  return {
    conteudo,
    pagina: 0,
    tamanho: 10,
    totalElementos: conteudo.length,
    totalPaginas: conteudo.length === 0 ? 0 : 1,
    ...dados,
  };
}

export function umResumo(dados: Partial<Resumo> = {}): Resumo {
  return { totalEntradas: 0, totalSaidas: 0, saldo: 0, porCategoria: [], ...dados };
}