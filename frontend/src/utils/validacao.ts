import type { Categoria, LancamentoEntrada, TipoLancamento } from '../api/tipos';
import { DATA_MINIMA, hojeIso } from './datas';

/** Valores como digitados no formulário (tudo texto). */
export interface ValoresFormulario {
  descricao: string;
  valor: string;
  tipo: string;
  categoria: string;
  data: string;
}

export type ErrosFormulario = Partial<Record<keyof ValoresFormulario, string>>;

export const VALOR_MAXIMO = 999999999.99;

/**
 * Converte "1234,56" ou "1234.56" em número. Devolve null se o texto não for um número
 * com no máximo 2 casas decimais (separador de milhar não é aceito).
 */
export function converterValor(texto: string): number | null {
  const limpo = texto.trim();
  if (!/^-?\d+([.,]\d{1,2})?$/.test(limpo)) {
    return null;
  }
  return Number(limpo.replace(',', '.'));
}

/** Mesmas regras do back-end (RN-01 a RN-03). Devolve um objeto vazio quando tudo é válido. */
export function validarFormulario(valores: ValoresFormulario, hoje: string = hojeIso()): ErrosFormulario {
  const erros: ErrosFormulario = {};

  const tamanho = valores.descricao.trim().length;
  if (tamanho < 3 || tamanho > 100) {
    erros.descricao = 'deve ter entre 3 e 100 caracteres';
  }

  if (valores.valor.trim() === '') {
    erros.valor = 'é obrigatório';
  } else {
    const numero = converterValor(valores.valor);
    if (numero === null) {
      erros.valor = 'informe um número com até 2 casas decimais';
    } else if (numero <= 0) {
      erros.valor = 'deve ser maior que zero';
    } else if (numero > VALOR_MAXIMO) {
      erros.valor = `deve ser no máximo ${VALOR_MAXIMO}`;
    }
  }

  if (valores.tipo === '') {
    erros.tipo = 'é obrigatório';
  }
  if (valores.categoria === '') {
    erros.categoria = 'é obrigatória';
  }

  if (valores.data === '') {
    erros.data = 'é obrigatória';
  } else if (valores.data > hoje) {
    erros.data = 'não pode ser futura';
  } else if (valores.data < DATA_MINIMA) {
    erros.data = `não pode ser anterior a ${DATA_MINIMA}`;
  }

  return erros;
}

/** Converte valores válidos do formulário no corpo enviado à API. */
export function paraEntrada(valores: ValoresFormulario): LancamentoEntrada {
  return {
    descricao: valores.descricao.trim(),
    valor: converterValor(valores.valor) as number,
    tipo: valores.tipo as TipoLancamento,
    categoria: valores.categoria as Categoria,
    data: valores.data,
  };
}
