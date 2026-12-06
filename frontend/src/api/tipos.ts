export type TipoLancamento = 'ENTRADA' | 'SAIDA';

export type Categoria =
  | 'SALARIO'
  | 'VENDAS'
  | 'ALIMENTACAO'
  | 'MORADIA'
  | 'TRANSPORTE'
  | 'LAZER'
  | 'SAUDE'
  | 'OUTROS';

export const CATEGORIAS: ReadonlyArray<{ valor: Categoria; rotulo: string }> = [
  { valor: 'SALARIO', rotulo: 'Salário' },
  { valor: 'VENDAS', rotulo: 'Vendas' },
  { valor: 'ALIMENTACAO', rotulo: 'Alimentação' },
  { valor: 'MORADIA', rotulo: 'Moradia' },
  { valor: 'TRANSPORTE', rotulo: 'Transporte' },
  { valor: 'LAZER', rotulo: 'Lazer' },
  { valor: 'SAUDE', rotulo: 'Saúde' },
  { valor: 'OUTROS', rotulo: 'Outros' },
];

export const TIPOS: ReadonlyArray<{ valor: TipoLancamento; rotulo: string }> = [
  { valor: 'ENTRADA', rotulo: 'Entrada' },
  { valor: 'SAIDA', rotulo: 'Saída' },
];

export interface Lancamento {
  id: number;
  descricao: string;
  valor: number;
  tipo: TipoLancamento;
  categoria: Categoria;
  data: string; // yyyy-MM-dd
  criadoEm: string;
}

/** Corpo enviado em POST e PUT. */
export interface LancamentoEntrada {
  descricao: string;
  valor: number;
  tipo: TipoLancamento;
  categoria: Categoria;
  data: string;
}

export interface Pagina<T> {
  conteudo: T[];
  pagina: number;
  tamanho: number;
  totalElementos: number;
  totalPaginas: number;
}

export interface TotalCategoria {
  categoria: Categoria;
  totalEntradas: number;
  totalSaidas: number;
}

export interface Resumo {
  totalEntradas: number;
  totalSaidas: number;
  saldo: number;
  porCategoria: TotalCategoria[];
}

export interface Periodo {
  dataInicio?: string;
  dataFim?: string;
}

export interface FiltrosLancamento extends Periodo {
  tipo?: TipoLancamento | '';
  categoria?: Categoria | '';
}

export interface ErroCampo {
  campo: string;
  mensagem: string;
}
