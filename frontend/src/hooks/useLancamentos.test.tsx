import { act, renderHook, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '../api/ApiError';
import { listarLancamentos, obterResumo } from '../api/lancamentosApi';
import type { Lancamento, Pagina } from '../api/tipos';
import { umLancamento, umResumo } from '../test/fabricas';
import { TAMANHO_PAGINA, useLancamentos } from './useLancamentos';

vi.mock('../api/lancamentosApi', () => ({
  listarLancamentos: vi.fn(),
  obterResumo: vi.fn(),
}));

const listarMock = vi.mocked(listarLancamentos);
const resumoMock = vi.mocked(obterResumo);

function umaPagina(conteudo: Lancamento[]): Pagina<Lancamento> {
  return { conteudo, pagina: 0, tamanho: TAMANHO_PAGINA, totalElementos: conteudo.length, totalPaginas: 1 };
}

beforeEach(() => {
  vi.resetAllMocks();
});

describe('RF-02 / RF-06: hook useLancamentos', () => {
  it('começa carregando e, depois da resposta, entrega a página e o resumo', async () => {
    const lancamento = umLancamento({ descricao: 'Mercado' });
    const resumo = umResumo({ totalEntradas: 100, saldo: 100 });
    listarMock.mockResolvedValue(umaPagina([lancamento]));
    resumoMock.mockResolvedValue(resumo);

    const { result } = renderHook(() => useLancamentos({}, 0));

    expect(result.current.carregando).toBe(true);
    expect(result.current.pagina).toBeNull();
    await waitFor(() => expect(result.current.carregando).toBe(false));
    expect(result.current.erro).toBeNull();
    expect(result.current.pagina?.conteudo).toEqual([lancamento]);
    expect(result.current.resumo).toEqual(resumo);
  });

  it('RN-07: pede a página informada com o tamanho padrão de 10', async () => {
    listarMock.mockResolvedValue(umaPagina([]));
    resumoMock.mockResolvedValue(umResumo());

    const { result } = renderHook(() => useLancamentos({}, 2));

    await waitFor(() => expect(result.current.carregando).toBe(false));
    expect(TAMANHO_PAGINA).toBe(10);
    expect(listarMock).toHaveBeenCalledWith(expect.anything(), 2, 10);
  });

  it('RF-02: o tipo e a categoria vão só para a listagem; o resumo recebe só o período', async () => {
    listarMock.mockResolvedValue(umaPagina([]));
    resumoMock.mockResolvedValue(umResumo());
    const filtros = {
      tipo: 'SAIDA' as const,
      categoria: 'MORADIA' as const,
      dataInicio: '2026-12-01',
      dataFim: '2026-12-09',
    };

    const { result } = renderHook(() => useLancamentos(filtros, 0));

    await waitFor(() => expect(result.current.carregando).toBe(false));
    expect(listarMock).toHaveBeenCalledWith(filtros, 0, 10);
    expect(resumoMock).toHaveBeenCalledWith({ dataInicio: '2026-12-01', dataFim: '2026-12-09' });
  });

  it('erro da API: mantém o ApiError recebido e para de carregar', async () => {
    const erro = new ApiError(400, 'REQUISICAO_INVALIDA', 'Requisição inválida.');
    listarMock.mockRejectedValue(erro);
    resumoMock.mockResolvedValue(umResumo());

    const { result } = renderHook(() => useLancamentos({}, 0));

    await waitFor(() => expect(result.current.carregando).toBe(false));
    expect(result.current.erro).toBe(erro);
    expect(result.current.pagina).toBeNull();
  });

  it('erro que não é ApiError vira um ApiError de rede com mensagem genérica', async () => {
    listarMock.mockRejectedValue(new Error('falha qualquer'));
    resumoMock.mockResolvedValue(umResumo());

    const { result } = renderHook(() => useLancamentos({}, 0));

    await waitFor(() => expect(result.current.carregando).toBe(false));
    expect(result.current.erro).toBeInstanceOf(ApiError);
    expect(result.current.erro?.codigo).toBe('REDE');
    expect(result.current.erro?.message).toBe('Erro inesperado.');
  });

  it('recarregar faz uma nova consulta com os mesmos filtros', async () => {
    listarMock.mockResolvedValue(umaPagina([]));
    resumoMock.mockResolvedValue(umResumo());

    const { result } = renderHook(() => useLancamentos({}, 0));
    await waitFor(() => expect(result.current.carregando).toBe(false));
    expect(listarMock).toHaveBeenCalledTimes(1);

    act(() => result.current.recarregar());

    await waitFor(() => expect(listarMock).toHaveBeenCalledTimes(2));
    await waitFor(() => expect(result.current.carregando).toBe(false));
  });

  it('descarta a resposta antiga quando a página muda antes dela chegar', async () => {
    let resolverAntiga: (pagina: Pagina<Lancamento>) => void = () => {};
    const antiga = umLancamento({ descricao: 'Resposta antiga' });
    const nova = umLancamento({ descricao: 'Resposta nova' });
    listarMock
      .mockImplementationOnce(() => new Promise((resolve) => (resolverAntiga = resolve)))
      .mockResolvedValueOnce(umaPagina([nova]));
    resumoMock.mockResolvedValue(umResumo());

    const { result, rerender } = renderHook(({ pagina }) => useLancamentos({}, pagina), {
      initialProps: { pagina: 0 },
    });
    rerender({ pagina: 1 });
    await waitFor(() => expect(result.current.pagina?.conteudo).toEqual([nova]));

    await act(async () => resolverAntiga(umaPagina([antiga])));

    expect(result.current.pagina?.conteudo).toEqual([nova]);
  });
});
