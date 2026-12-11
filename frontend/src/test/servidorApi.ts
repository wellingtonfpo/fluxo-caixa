// API simulada com MSW para os testes de integração do front-end (T6).
// Os handlers guardam estado em memória e seguem o contrato da seção 4 do enunciado.
import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import type { Lancamento, LancamentoEntrada, Resumo } from '../api/tipos';

export const URL_API = 'http://localhost:8080/api/lancamentos';

interface Estado {
  lancamentos: Lancamento[];
  proximoId: number;
  /** Todas as requisições recebidas, para os testes verificarem parâmetros enviados. */
  requisicoes: Request[];
}

export const banco: Estado = { lancamentos: [], proximoId: 1, requisicoes: [] };

export function reiniciarBanco(lancamentos: Lancamento[] = []) {
  banco.lancamentos = lancamentos.map((l) => ({ ...l }));
  banco.proximoId = Math.max(0, ...lancamentos.map((l) => l.id)) + 1;
  banco.requisicoes = [];
}

/** URLs das requisições GET feitas a um caminho (lista ou resumo). */
export function consultasFeitas(caminho: '' | '/resumo'): URL[] {
  return banco.requisicoes
    .filter((r) => r.method === 'GET')
    .map((r) => new URL(r.url))
    .filter((u) => u.pathname === `/api/lancamentos${caminho}`);
}

function erro(status: number, codigo: string, mensagem: string) {
  return HttpResponse.json({ status, codigo, mensagem, erros: [] }, { status });
}

function saldo(lista: Lancamento[]) {
  return lista.reduce((s, l) => s + (l.tipo === 'ENTRADA' ? l.valor : -l.valor), 0);
}

function noPeriodo(l: Lancamento, inicio: string | null, fim: string | null) {
  return (!inicio || l.data >= inicio) && (!fim || l.data <= fim);
}

const arredondar = (n: number) => Math.round(n * 100) / 100;

export const handlers = [
  http.get(`${URL_API}/resumo`, ({ request }) => {
    const q = new URL(request.url).searchParams;
    const doPeriodo = banco.lancamentos.filter((l) => noPeriodo(l, q.get('dataInicio'), q.get('dataFim')));
    const entradas = doPeriodo.filter((l) => l.tipo === 'ENTRADA').reduce((s, l) => s + l.valor, 0);
    const saidas = doPeriodo.filter((l) => l.tipo === 'SAIDA').reduce((s, l) => s + l.valor, 0);
    const resumo: Resumo = {
      totalEntradas: arredondar(entradas),
      totalSaidas: arredondar(saidas),
      saldo: arredondar(entradas - saidas),
      porCategoria: [],
    };
    return HttpResponse.json(resumo);
  }),

  http.get(URL_API, ({ request }) => {
    const q = new URL(request.url).searchParams;
    const pagina = Number(q.get('page') ?? 0);
    const tamanho = Number(q.get('size') ?? 10);
    const filtrados = banco.lancamentos
      .filter((l) => !q.get('tipo') || l.tipo === q.get('tipo'))
      .filter((l) => !q.get('categoria') || l.categoria === q.get('categoria'))
      .filter((l) => noPeriodo(l, q.get('dataInicio'), q.get('dataFim')))
      .sort((a, b) => (a.data === b.data ? b.id - a.id : a.data < b.data ? 1 : -1));
    return HttpResponse.json({
      conteudo: filtrados.slice(pagina * tamanho, (pagina + 1) * tamanho),
      pagina,
      tamanho,
      totalElementos: filtrados.length,
      totalPaginas: Math.ceil(filtrados.length / tamanho),
    });
  }),

  http.post(URL_API, async ({ request }) => {
    const dados = (await request.json()) as LancamentoEntrada;
    const novo: Lancamento = { ...dados, id: banco.proximoId++, criadoEm: '2026-12-10T15:00:00Z' };
    if (saldo([...banco.lancamentos, novo]) < 0) {
      return erro(422, 'SALDO_INSUFICIENTE', 'A operação deixaria o saldo negativo.');
    }
    banco.lancamentos.push(novo);
    return HttpResponse.json(novo, { status: 201, headers: { Location: `/api/lancamentos/${novo.id}` } });
  }),

  http.put(`${URL_API}/:id`, async ({ request, params }) => {
    const id = Number(params.id);
    const indice = banco.lancamentos.findIndex((l) => l.id === id);
    if (indice < 0) return erro(404, 'NAO_ENCONTRADO', `Lançamento ${id} não encontrado.`);
    const atualizado = { ...banco.lancamentos[indice], ...((await request.json()) as LancamentoEntrada) };
    const outros = banco.lancamentos.filter((l) => l.id !== id);
    if (saldo([...outros, atualizado]) < 0) {
      return erro(422, 'SALDO_INSUFICIENTE', 'A operação deixaria o saldo negativo.');
    }
    banco.lancamentos[indice] = atualizado;
    return HttpResponse.json(atualizado);
  }),

  http.delete(`${URL_API}/:id`, ({ params }) => {
    const id = Number(params.id);
    if (!banco.lancamentos.some((l) => l.id === id)) return erro(404, 'NAO_ENCONTRADO', 'Não encontrado.');
    const restantes = banco.lancamentos.filter((l) => l.id !== id);
    if (saldo(restantes) < 0) {
      return erro(422, 'SALDO_INSUFICIENTE', 'A operação deixaria o saldo negativo.');
    }
    banco.lancamentos = restantes;
    return new HttpResponse(null, { status: 204 });
  }),
];

export const servidor = setupServer(...handlers);

servidor.events.on('request:start', ({ request }) => {
  banco.requisicoes.push(request.clone());
});
