import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from './ApiError';
import {
  atualizarLancamento,
  criarLancamento,
  excluirLancamento,
  listarLancamentos,
  montarQuery,
  obterResumo,
  URL_BASE,
} from './lancamentosApi';

function resposta(corpo: unknown, status = 200): Response {
  return new Response(corpo === undefined ? null : JSON.stringify(corpo), { status });
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('montarQuery', () => {
  it('devolve string vazia quando não há parâmetros úteis', () => {
    expect(montarQuery({})).toBe('');
    expect(montarQuery({ tipo: undefined, categoria: null, dataInicio: '' })).toBe('');
  });

  it('ignora vazios, mas mantém o zero (page=0)', () => {
    expect(montarQuery({ tipo: 'ENTRADA', categoria: '', page: 0, size: 10 })).toBe(
      '?tipo=ENTRADA&page=0&size=10',
    );
  });

  it('codifica caracteres especiais', () => {
    expect(montarQuery({ categoria: 'A B' })).toBe('?categoria=A+B');
  });
});

describe('chamadas à API', () => {
  it('listarLancamentos envia filtros, página e tamanho', async () => {
    const fetchMock = vi.fn().mockResolvedValue(resposta({ conteudo: [] }));
    vi.stubGlobal('fetch', fetchMock);

    await listarLancamentos({ tipo: 'SAIDA', categoria: 'LAZER', dataInicio: '2026-12-01', dataFim: '2026-12-09' }, 2, 5);

    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe(
      URL_BASE + '/api/lancamentos?tipo=SAIDA&categoria=LAZER&dataInicio=2026-12-01&dataFim=2026-12-09&page=2&size=5',
    );
    expect(init.headers['Content-Type']).toBe('application/json');
  });

  it('obterResumo envia apenas o período', async () => {
    const fetchMock = vi.fn().mockResolvedValue(resposta({ saldo: 0 }));
    vi.stubGlobal('fetch', fetchMock);

    await obterResumo({ dataInicio: '2026-12-01' });

    expect(fetchMock.mock.calls[0][0]).toBe(URL_BASE + '/api/lancamentos/resumo?dataInicio=2026-12-01');
  });

  it('criarLancamento usa POST com o corpo em JSON', async () => {
    const dados = { descricao: 'Bolo', valor: 10, tipo: 'ENTRADA', categoria: 'VENDAS', data: '2026-12-09' } as const;
    const fetchMock = vi.fn().mockResolvedValue(resposta({ id: 1, ...dados }, 201));
    vi.stubGlobal('fetch', fetchMock);

    const criado = await criarLancamento(dados);

    const init = fetchMock.mock.calls[0][1];
    expect(init.method).toBe('POST');
    expect(JSON.parse(init.body)).toEqual(dados);
    expect(criado.id).toBe(1);
  });

  it('atualizarLancamento usa PUT no recurso informado', async () => {
    const fetchMock = vi.fn().mockResolvedValue(resposta({ id: 7 }));
    vi.stubGlobal('fetch', fetchMock);

    await atualizarLancamento(7, { descricao: 'Bolo', valor: 10, tipo: 'ENTRADA', categoria: 'VENDAS', data: '2026-12-09' });

    expect(fetchMock.mock.calls[0][0]).toBe(URL_BASE + '/api/lancamentos/7');
    expect(fetchMock.mock.calls[0][1].method).toBe('PUT');
  });

  it('excluirLancamento trata 204 sem corpo e devolve undefined', async () => {
    const fetchMock = vi.fn().mockResolvedValue(new Response(null, { status: 204 }));
    vi.stubGlobal('fetch', fetchMock);

    await expect(excluirLancamento(3)).resolves.toBeUndefined();
    expect(fetchMock.mock.calls[0][1].method).toBe('DELETE');
  });
});

describe('tratamento de erros', () => {
  it('converte erro com JSON em ApiError preservando status, código e erros por campo', async () => {
    const corpo = {
      codigo: 'VALIDACAO',
      mensagem: 'Dados inválidos.',
      erros: [{ campo: 'descricao', mensagem: 'tamanho inválido' }],
    };
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(resposta(corpo, 400)));

    const erro = await criarLancamento({
      descricao: 'x',
      valor: 1,
      tipo: 'ENTRADA',
      categoria: 'VENDAS',
      data: '2026-12-09',
    }).catch((e: unknown) => e);

    expect(erro).toBeInstanceOf(ApiError);
    expect(erro).toMatchObject({ status: 400, codigo: 'VALIDACAO', message: 'Dados inválidos.', erros: corpo.erros });
  });

  it('usa valores padrão quando o erro não tem JSON', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('<html>falhou</html>', { status: 500 })));

    const erro = await obterResumo().catch((e: unknown) => e);

    expect(erro).toBeInstanceOf(ApiError);
    expect(erro).toMatchObject({ status: 500, codigo: 'ERRO_DESCONHECIDO', message: 'Erro inesperado.', erros: [] });
  });

  it('converte falha de rede em ApiError com status 0 e código REDE', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')));

    const erro = await obterResumo().catch((e: unknown) => e);

    expect(erro).toBeInstanceOf(ApiError);
    expect(erro).toMatchObject({ status: 0, codigo: 'REDE' });
  });
});
