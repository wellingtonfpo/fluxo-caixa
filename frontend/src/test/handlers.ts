import { http, HttpResponse } from 'msw';
import type { Lancamento, LancamentoEntrada, Resumo, TotalCategoria } from '../api/tipos';

export interface RegistroRequisicao {
  metodo: string;
  url: URL;
  corpo?: unknown;
}

/** Estado em memória compartilhado pelos handlers (a "base de dados" da API falsa). */
export const estadoApi = {
  lancamentos: [] as Lancamento[],
  proximoId: 1,
  requisicoes: [] as RegistroRequisicao[],
};

export function resetarEstado(iniciais: Lancamento[] = []): void {
  estadoApi.lancamentos = iniciais.map((l) => ({ ...l }));
  estadoApi.proximoId = iniciais.reduce((max, l) => Math.max(max, l.id), 0) + 1;
  estadoApi.requisicoes = [];
}

/** Requisições interceptadas por método e final do caminho (ex.: GET, '/resumo'). */
export function requisicoes(metodo: string, trecho: string): RegistroRequisicao[] {
  return estadoApi.requisicoes.filter((r) => r.metodo === metodo && r.url.pathname.endsWith(trecho));
}

function filtrar(url: URL): Lancamento[] {
  const tipo = url.searchParams.get('tipo');
  const categoria = url.searchParams.get('categoria');
  const inicio = url.searchParams.get('dataInicio');
  const fim = url.searchParams.get('dataFim');
  return estadoApi.lancamentos.filter(
    (l) =>
      (!tipo || l.tipo === tipo) &&
      (!categoria || l.categoria === categoria) &&
      (!inicio || l.data >= inicio) &&
      (!fim || l.data <= fim),
  );
}

function calcularResumo(url: URL): Resumo {
  const inicio = url.searchParams.get('dataInicio');
  const fim = url.searchParams.get('dataFim');
  const itens = estadoApi.lancamentos.filter((l) => (!inicio || l.data >= inicio) && (!fim || l.data <= fim));
  const porCategoria = new Map<string, TotalCategoria>();
  let totalEntradas = 0;
  let totalSaidas = 0;
  for (const l of itens) {
    const linha = porCategoria.get(l.categoria) ?? { categoria: l.categoria, totalEntradas: 0, totalSaidas: 0 };
    if (l.tipo === 'ENTRADA') {
      totalEntradas += l.valor;
      linha.totalEntradas += l.valor;
    } else {
      totalSaidas += l.valor;
      linha.totalSaidas += l.valor;
    }
    porCategoria.set(l.categoria, linha);
  }
  return {
    totalEntradas,
    totalSaidas,
    saldo: totalEntradas - totalSaidas,
    porCategoria: [...porCategoria.values()].sort((a, b) => a.categoria.localeCompare(b.categoria)),
  };
}

export const handlers = [
  http.get('*/api/lancamentos/resumo', ({ request }) => {
    const url = new URL(request.url);
    estadoApi.requisicoes.push({ metodo: 'GET', url });
    return HttpResponse.json(calcularResumo(url));
  }),

  http.get('*/api/lancamentos', ({ request }) => {
    const url = new URL(request.url);
    estadoApi.requisicoes.push({ metodo: 'GET', url });
    const pagina = Number(url.searchParams.get('page') ?? 0);
    const tamanho = Number(url.searchParams.get('size') ?? 10);
    // RN-07: data DESC, id DESC
    const ordenados = filtrar(url).sort((a, b) => (a.data === b.data ? b.id - a.id : b.data.localeCompare(a.data)));
    return HttpResponse.json({
      conteudo: ordenados.slice(pagina * tamanho, (pagina + 1) * tamanho),
      pagina,
      tamanho,
      totalElementos: ordenados.length,
      totalPaginas: Math.ceil(ordenados.length / tamanho),
    });
  }),

  http.post('*/api/lancamentos', async ({ request }) => {
    const url = new URL(request.url);
    const corpo = (await request.json()) as LancamentoEntrada;
    estadoApi.requisicoes.push({ metodo: 'POST', url, corpo });
    const criado: Lancamento = { id: estadoApi.proximoId++, criadoEm: '2026-12-09T09:00:00', ...corpo };
    estadoApi.lancamentos.push(criado);
    return HttpResponse.json(criado, { status: 201 });
  }),

  http.put('*/api/lancamentos/:id', async ({ request, params }) => {
    const url = new URL(request.url);
    const corpo = (await request.json()) as LancamentoEntrada;
    estadoApi.requisicoes.push({ metodo: 'PUT', url, corpo });
    const indice = estadoApi.lancamentos.findIndex((l) => l.id === Number(params.id));
    if (indice < 0) {
      return HttpResponse.json({ codigo: 'NAO_ENCONTRADO', mensagem: 'Lançamento não encontrado.' }, { status: 404 });
    }
    estadoApi.lancamentos[indice] = { ...estadoApi.lancamentos[indice], ...corpo };
    return HttpResponse.json(estadoApi.lancamentos[indice]);
  }),

  http.delete('*/api/lancamentos/:id', ({ request, params }) => {
    const url = new URL(request.url);
    estadoApi.requisicoes.push({ metodo: 'DELETE', url });
    const antes = estadoApi.lancamentos.length;
    estadoApi.lancamentos = estadoApi.lancamentos.filter((l) => l.id !== Number(params.id));
    if (estadoApi.lancamentos.length === antes) {
      return HttpResponse.json({ codigo: 'NAO_ENCONTRADO', mensagem: 'Lançamento não encontrado.' }, { status: 404 });
    }
    return new HttpResponse(null, { status: 204 });
  }),
];
