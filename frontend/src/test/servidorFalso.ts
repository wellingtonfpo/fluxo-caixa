import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import type { Lancamento, LancamentoEntrada } from '../api/tipos';

/**
 * API simulada com ESTADO: o POST realmente adiciona na lista, o PUT altera, o DELETE remove
 * e o resumo é recalculado a partir do que está guardado.
 */
let lancamentos: Lancamento[] = [];
let proximoId = 100;

/** URLs recebidas, para conferir os parâmetros que a tela realmente enviou. */
export const urlsListagem: URL[] = [];
export const urlsResumo: URL[] = [];

export function iniciarDados(iniciais: Lancamento[] = []) {
  lancamentos = [...iniciais];
  proximoId = 100;
  urlsListagem.length = 0;
  urlsResumo.length = 0;
}

function doPeriodo(url: URL): Lancamento[] {
  const dataInicio = url.searchParams.get('dataInicio');
  const dataFim = url.searchParams.get('dataFim');
  return lancamentos
    .filter((l) => !dataInicio || l.data >= dataInicio)
    .filter((l) => !dataFim || l.data <= dataFim);
}

function aplicarFiltros(url: URL): Lancamento[] {
  const tipo = url.searchParams.get('tipo');
  const categoria = url.searchParams.get('categoria');
  return doPeriodo(url)
    .filter((l) => !tipo || l.tipo === tipo)
    .filter((l) => !categoria || l.categoria === categoria)
    .sort((a, b) => (a.data === b.data ? b.id - a.id : a.data < b.data ? 1 : -1)); // RN-07
}

function resumo(url: URL) {
  // o resumo respeita só o período (RF-06): "tipo" e "categoria" são ignorados de propósito
  const lista = doPeriodo(url);
  const soma = (tipo: string) =>
    lista.filter((l) => l.tipo === tipo).reduce((total, l) => total + l.valor, 0);
  const totalEntradas = soma('ENTRADA');
  const totalSaidas = soma('SAIDA');
  return { totalEntradas, totalSaidas, saldo: totalEntradas - totalSaidas, porCategoria: [] };
}

export const servidor = setupServer(
  http.get('*/api/lancamentos/resumo', ({ request }) => {
    const url = new URL(request.url);
    urlsResumo.push(url);
    return HttpResponse.json(resumo(url));
  }),

  http.get('*/api/lancamentos', ({ request }) => {
    const url = new URL(request.url);
    urlsListagem.push(url);
    const pagina = Number(url.searchParams.get('page') ?? 0);
    const tamanho = Number(url.searchParams.get('size') ?? 10);
    const filtrados = aplicarFiltros(url);
    return HttpResponse.json({
      conteudo: filtrados.slice(pagina * tamanho, (pagina + 1) * tamanho),
      pagina,
      tamanho,
      totalElementos: filtrados.length,
      totalPaginas: Math.ceil(filtrados.length / tamanho),
    });
  }),

  http.post('*/api/lancamentos', async ({ request }) => {
    const corpo = (await request.json()) as LancamentoEntrada;
    const novo: Lancamento = { ...corpo, id: proximoId++, criadoEm: '2026-12-09T12:00:00Z' };
    lancamentos = [novo, ...lancamentos];
    return HttpResponse.json(novo, { status: 201 });
  }),

  http.put('*/api/lancamentos/:id', async ({ request, params }) => {
    const corpo = (await request.json()) as LancamentoEntrada;
    const id = Number(params.id);
    const atual = lancamentos.find((l) => l.id === id);
    if (!atual) {
      return HttpResponse.json(
        { status: 404, codigo: 'NAO_ENCONTRADO', mensagem: 'Lançamento não encontrado.', erros: [] },
        { status: 404 },
      );
    }
    const atualizado: Lancamento = { ...atual, ...corpo };
    lancamentos = lancamentos.map((l) => (l.id === id ? atualizado : l));
    return HttpResponse.json(atualizado);
  }),

  http.delete('*/api/lancamentos/:id', ({ params }) => {
    lancamentos = lancamentos.filter((l) => l.id !== Number(params.id));
    return new HttpResponse(null, { status: 204 });
  }),
);
