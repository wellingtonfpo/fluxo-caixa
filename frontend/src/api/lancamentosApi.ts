import { ApiError } from './ApiError';
import type {
  FiltrosLancamento,
  Lancamento,
  LancamentoEntrada,
  Pagina,
  Periodo,
  Resumo,
} from './tipos';

export const URL_BASE = import.meta.env.VITE_API_URL ?? 'http://localhost:8080';

type ParametrosQuery = Record<string, string | number | undefined | null>;

export function montarQuery(parametros: ParametrosQuery): string {
  const query = new URLSearchParams();
  for (const [chave, valor] of Object.entries(parametros)) {
    if (valor !== undefined && valor !== null && valor !== '') {
      query.set(chave, String(valor));
    }
  }
  const texto = query.toString();
  return texto ? `?${texto}` : '';
}

async function requisitar<T>(caminho: string, init?: RequestInit): Promise<T> {
  let resposta: Response;
  try {
    resposta = await fetch(`${URL_BASE}${caminho}`, {
      ...init,
      headers: { 'Content-Type': 'application/json', ...init?.headers },
    });
  } catch {
    throw new ApiError(0, 'REDE', 'Não foi possível conectar ao servidor.');
  }

  if (!resposta.ok) {
    let corpo: { codigo?: string; mensagem?: string; erros?: ApiError['erros'] } = {};
    try {
      corpo = await resposta.json();
    } catch {
      // resposta sem JSON: usa a mensagem padrão
    }
    throw new ApiError(
      resposta.status,
      corpo.codigo ?? 'ERRO_DESCONHECIDO',
      corpo.mensagem ?? 'Erro inesperado.',
      corpo.erros ?? [],
    );
  }

  if (resposta.status === 204) {
    return undefined as T;
  }
  return (await resposta.json()) as T;
}

export function listarLancamentos(
  filtros: FiltrosLancamento,
  pagina = 0,
  tamanho = 10,
): Promise<Pagina<Lancamento>> {
  const query = montarQuery({
    tipo: filtros.tipo,
    categoria: filtros.categoria,
    dataInicio: filtros.dataInicio,
    dataFim: filtros.dataFim,
    page: pagina,
    size: tamanho,
  });
  return requisitar(`/api/lancamentos${query}`);
}

export function obterResumo(periodo: Periodo = {}): Promise<Resumo> {
  const query = montarQuery({ dataInicio: periodo.dataInicio, dataFim: periodo.dataFim });
  return requisitar(`/api/lancamentos/resumo${query}`);
}

export function criarLancamento(dados: LancamentoEntrada): Promise<Lancamento> {
  return requisitar('/api/lancamentos', { method: 'POST', body: JSON.stringify(dados) });
}

export function atualizarLancamento(id: number, dados: LancamentoEntrada): Promise<Lancamento> {
  return requisitar(`/api/lancamentos/${id}`, { method: 'PUT', body: JSON.stringify(dados) });
}

export function excluirLancamento(id: number): Promise<void> {
  return requisitar(`/api/lancamentos/${id}`, { method: 'DELETE' });
}
