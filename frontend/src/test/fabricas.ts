// Object Mother: dados de teste do front-end com valores padrão válidos.
import type { Lancamento, Pagina, Resumo } from '../api/tipos';
import type { ValoresFormulario } from '../utils/validacao';

/** "Hoje" fixo usado nos testes que dependem de data. */
export const HOJE = '2026-12-10';
export const AGORA = new Date(2026, 11, 10, 12, 0, 0);

let proximoId = 1;

export function umLancamento(dados: Partial<Lancamento> = {}): Lancamento {
  return {
    id: proximoId++,
    descricao: 'Salário de dezembro',
    valor: 3500,
    tipo: 'ENTRADA',
    categoria: 'SALARIO',
    data: HOJE,
    criadoEm: '2026-12-10T15:00:00Z',
    ...dados,
  };
}

export function umaSaida(dados: Partial<Lancamento> = {}): Lancamento {
  return umLancamento({ descricao: 'Aluguel', valor: 1200.5, tipo: 'SAIDA', categoria: 'MORADIA', ...dados });
}

export function umResumo(dados: Partial<Resumo> = {}): Resumo {
  return { totalEntradas: 0, totalSaidas: 0, saldo: 0, porCategoria: [], ...dados };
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

export function valoresValidos(dados: Partial<ValoresFormulario> = {}): ValoresFormulario {
  return { descricao: 'Mercado', valor: '150,90', tipo: 'SAIDA', categoria: 'ALIMENTACAO', data: HOJE, ...dados };
}

/** Normaliza o espaço não separável (U+00A0) que o Intl coloca em "R$ 1,00". */
export function semNbsp(texto: string | null | undefined): string {
  return (texto ?? '').replace(/ /g, ' ');
}
