import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import type { Lancamento, LancamentoEntrada, Resumo } from '../api/tipos';
import { URL_BASE } from '../api/lancamentosApi';

/**
 * API simulada com estado, no mesmo contrato do back-end:
 * guarda os lançamentos em memória, aplica filtros, paginação, ordenação (data e id decrescentes)
 * e a regra de saldo (RN-04). Também registra as requisições recebidas, para os testes verificarem
 * os parâmetros enviados.
 */
export function criarApiFake(iniciais: Lancamento[] = []) {
  let lancamentos: Lancamento[] = [...iniciais];
  let proximoId = Math.max(0, ...iniciais.map((l) => l.id)) + 1;
  const requisicoes: URL[] = [];

  const api = (caminho: string) => `${URL_BASE}/api/lancamentos${caminho}`;

  function erro(status: number, codigo: string, mensagem: string, erros: unknown[] = []) {
    return HttpResponse.json({ status, codigo, mensagem, erros }, { status });
  }

  function saldoTotal(lista: Lancamento[]) {
    return lista.reduce((s, l) => s + (l.tipo === 'ENTRADA' ? l.valor : -l.valor), 0);
  }

  function noPeriodo(l: Lancamento, url: URL) {
    const inicio = url.searchParams.get('dataInicio');
    const fim = url.searchParams.get('dataFim');
    return (!inicio || l.data >= inicio) && (!fim || l.data <= fim);
  }

  const handlers = [
    http.get(api('/resumo'), ({ request }) => {
      const url = new URL(request.url);
      requisicoes.push(url);
      const doPeriodo = lancamentos.filter((l) => noPeriodo(l, url));
      const totalEntradas = doPeriodo.filter((l) => l.tipo === 'ENTRADA').reduce((s, l) => s + l.valor, 0);
      const totalSaidas = doPeriodo.filter((l) => l.tipo === 'SAIDA').reduce((s, l) => s + l.valor, 0);
      const resumo: Resumo = { totalEntradas, totalSaidas, saldo: totalEntradas - totalSaidas, porCategoria: [] };
      return HttpResponse.json(resumo);
    }),

    http.get(api(''), ({ request }) => {
      const url = new URL(request.url);
      requisicoes.push(url);
      const tipo = url.searchParams.get('tipo');
      const categoria = url.searchParams.get('categoria');
      const pagina = Number(url.searchParams.get('page') ?? 0);
      const tamanho = Number(url.searchParams.get('size') ?? 10);
      const filtrados = lancamentos
        .filter((l) => (!tipo || l.tipo === tipo) && (!categoria || l.categoria === categoria) && noPeriodo(l, url))
        .sort((a, b) => (a.data === b.data ? b.id - a.id : b.data.localeCompare(a.data)));
      return HttpResponse.json({
        conteudo: filtrados.slice(pagina * tamanho, (pagina + 1) * tamanho),
        pagina,
        tamanho,
        totalElementos: filtrados.length,
        totalPaginas: Math.ceil(filtrados.length / tamanho),
      });
    }),

    http.post(api(''), async ({ request }) => {
      const dados = (await request.json()) as LancamentoEntrada;
      const novo: Lancamento = { ...dados, id: proximoId++, criadoEm: '2026-12-10T15:00:00Z' };
      if (saldoTotal([...lancamentos, novo]) < 0) {
        return erro(422, 'SALDO_INSUFICIENTE', 'A operação deixaria o saldo negativo.');
      }
      lancamentos = [...lancamentos, novo];
      return HttpResponse.json(novo, { status: 201, headers: { Location: `/api/lancamentos/${novo.id}` } });
    }),

    http.put(api('/:id'), async ({ params, request }) => {
      const id = Number(params.id);
      const dados = (await request.json()) as LancamentoEntrada;
      const atual = lancamentos.find((l) => l.id === id);
      if (!atual) {
        return erro(404, 'NAO_ENCONTRADO', `Lançamento ${id} não encontrado.`);
      }
      const atualizado = { ...atual, ...dados };
      const novaLista = lancamentos.map((l) => (l.id === id ? atualizado : l));
      if (saldoTotal(novaLista) < 0) {
        return erro(422, 'SALDO_INSUFICIENTE', 'A operação deixaria o saldo negativo.');
      }
      lancamentos = novaLista;
      return HttpResponse.json(atualizado);
    }),

    http.delete(api('/:id'), ({ params }) => {
      const id = Number(params.id);
      const restantes = lancamentos.filter((l) => l.id !== id);
      if (restantes.length === lancamentos.length) {
        return erro(404, 'NAO_ENCONTRADO', `Lançamento ${id} não encontrado.`);
      }
      if (saldoTotal(restantes) < 0) {
        return erro(422, 'SALDO_INSUFICIENTE', 'A operação deixaria o saldo negativo.');
      }
      lancamentos = restantes;
      return new HttpResponse(null, { status: 204 });
    }),
  ];

  return {
    handlers,
    requisicoes,
    lancamentos: () => lancamentos,
    /** Requisições de listagem (sem o resumo). */
    listagens: () => requisicoes.filter((u) => u.pathname === '/api/lancamentos'),
    resumos: () => requisicoes.filter((u) => u.pathname === '/api/lancamentos/resumo'),
    erro,
    api,
  };
}

export const servidor = setupServer();
