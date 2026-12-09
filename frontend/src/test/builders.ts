import type { Lancamento, Pagina, Resumo } from '../api/tipos';
import type { ValoresFormulario } from '../utils/validacao';

/** Intl.NumberFormat('pt-BR') separa o símbolo do número com U+00A0: normaliza para espaço comum. */
export function normalizarEspacos(texto: string | null | undefined): string {
  return (texto ?? '').replace(/[  ]/g, ' ').trim();
}

/** Data (yyyy-MM-dd, fuso local) de N dias atrás a partir de hoje. */
export function diasAtras(dias: number, base: Date = new Date()): string {
  const d = new Date(base.getFullYear(), base.getMonth(), base.getDate() - dias);
  const mm = String(d.getMonth() + 1).padStart(2, '0');
  const dd = String(d.getDate()).padStart(2, '0');
  return d.getFullYear() + '-' + mm + '-' + dd;
}

export function umLancamento(sobrescritas: Partial<Lancamento> = {}): Lancamento {
  return {
    id: 1,
    descricao: 'Venda de bolo',
    valor: 100,
    tipo: 'ENTRADA',
    categoria: 'VENDAS',
    data: diasAtras(0),
    criadoEm: '2026-12-01T10:00:00',
    ...sobrescritas,
  };
}

export function umaPagina(
  conteudo: Lancamento[] = [],
  sobrescritas: Partial<Pagina<Lancamento>> = {},
): Pagina<Lancamento> {
  return {
    conteudo,
    pagina: 0,
    tamanho: 10,
    totalElementos: conteudo.length,
    totalPaginas: conteudo.length === 0 ? 0 : 1,
    ...sobrescritas,
  };
}

export function umResumo(sobrescritas: Partial<Resumo> = {}): Resumo {
  return {
    totalEntradas: 1000,
    totalSaidas: 250,
    saldo: 750,
    porCategoria: [],
    ...sobrescritas,
  };
}

export function valoresValidos(sobrescritas: Partial<ValoresFormulario> = {}): ValoresFormulario {
  return {
    descricao: 'Venda de bolo',
    valor: '100,50',
    tipo: 'ENTRADA',
    categoria: 'VENDAS',
    data: diasAtras(0),
    ...sobrescritas,
  };
}
