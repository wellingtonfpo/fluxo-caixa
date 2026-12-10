import { umaEntrada, umLancamento } from '../test/fabricas';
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

function respostaJson(corpo: unknown, status = 200) {
  return new Response(JSON.stringify(corpo), { status, headers: { 'Content-Type': 'application/json' } });
}

describe('montarQuery', () => {
  it('ignora valores vazios, nulos e indefinidos', () => {
    expect(montarQuery({ tipo: 'SAIDA', categoria: '', dataInicio: undefined, dataFim: null, page: 0 })).toBe(
      '?tipo=SAIDA&page=0',
    );
  });

  it('devolve texto vazio quando não há parâmetros', () => {
    expect(montarQuery({ tipo: '' })).toBe('');
  });
});

describe('cliente HTTP', () => {
  const fetchMock = vi.fn<typeof fetch>();

  beforeEach(() => {
    vi.stubGlobal('fetch', fetchMock);
  });

  afterEach(() => {
    fetchMock.mockReset();
    vi.unstubAllGlobals();
  });

  it('RF-02: lista com filtros, página e tamanho na query', async () => {
    fetchMock.mockResolvedValue(respostaJson({ conteudo: [], pagina: 2, tamanho: 10, totalElementos: 0, totalPaginas: 0 }));

    await listarLancamentos({ tipo: 'ENTRADA', dataInicio: '2026-12-01' }, 2, 10);

    expect(fetchMock).toHaveBeenCalledWith(
      `${URL_BASE}/api/lancamentos?tipo=ENTRADA&dataInicio=2026-12-01&page=2&size=10`,
      expect.objectContaining({ headers: { 'Content-Type': 'application/json' } }),
    );
  });

  it('RF-06: o resumo envia apenas o período', async () => {
    fetchMock.mockResolvedValue(respostaJson({ totalEntradas: 0, totalSaidas: 0, saldo: 0, porCategoria: [] }));

    await obterResumo({ dataInicio: '2026-12-01', dataFim: '2026-12-31' });

    expect(fetchMock.mock.calls[0][0]).toBe(`${URL_BASE}/api/lancamentos/resumo?dataInicio=2026-12-01&dataFim=2026-12-31`);
  });

  it('RF-01: cria com POST e corpo JSON', async () => {
    const criado = umLancamento();
    fetchMock.mockResolvedValue(respostaJson(criado, 201));

    const resultado = await criarLancamento(umaEntrada());

    expect(resultado).toEqual(criado);
    expect(fetchMock.mock.calls[0][1]).toMatchObject({ method: 'POST', body: JSON.stringify(umaEntrada()) });
  });

  it('RF-04: atualiza com PUT no id', async () => {
    fetchMock.mockResolvedValue(respostaJson(umLancamento({ id: 7 })));

    await atualizarLancamento(7, umaEntrada());

    expect(fetchMock.mock.calls[0][0]).toBe(`${URL_BASE}/api/lancamentos/7`);
    expect(fetchMock.mock.calls[0][1]).toMatchObject({ method: 'PUT' });
  });

  it('RF-05: exclui com DELETE e trata 204 sem corpo', async () => {
    fetchMock.mockResolvedValue(new Response(null, { status: 204 }));

    await expect(excluirLancamento(7)).resolves.toBeUndefined();
    expect(fetchMock.mock.calls[0][1]).toMatchObject({ method: 'DELETE' });
  });

  it('RN-04: erro da API vira ApiError com status, código, mensagem e erros', async () => {
    fetchMock.mockResolvedValue(
      respostaJson({ status: 422, codigo: 'SALDO_INSUFICIENTE', mensagem: 'A operação deixaria o saldo negativo.', erros: [] }, 422),
    );

    await expect(criarLancamento(umaEntrada())).rejects.toMatchObject({
      status: 422,
      codigo: 'SALDO_INSUFICIENTE',
      message: 'A operação deixaria o saldo negativo.',
      erros: [],
    });
  });

  it('erro sem corpo JSON usa código e mensagem padrão', async () => {
    fetchMock.mockResolvedValue(new Response('falhou', { status: 502 }));

    await expect(excluirLancamento(1)).rejects.toMatchObject({
      status: 502,
      codigo: 'ERRO_DESCONHECIDO',
      message: 'Erro inesperado.',
    });
  });

  it('falha de rede vira ApiError com status 0 e código REDE', async () => {
    fetchMock.mockRejectedValue(new TypeError('Failed to fetch'));

    const erro = await obterResumo().catch((e: unknown) => e);

    expect(erro).toBeInstanceOf(ApiError);
    expect(erro).toMatchObject({ status: 0, codigo: 'REDE' });
  });
});
