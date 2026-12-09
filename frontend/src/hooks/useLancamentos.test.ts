import { act, renderHook, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '../api/ApiError';
import * as api from '../api/lancamentosApi';
import { umaPagina, umLancamento, umResumo } from '../test/builders';
import { TAMANHO_PAGINA, useLancamentos } from './useLancamentos';

vi.mock('../api/lancamentosApi');

const listar = vi.mocked(api.listarLancamentos);
const resumo = vi.mocked(api.obterResumo);

beforeEach(() => {
  vi.resetAllMocks();
});

describe('useLancamentos', () => {
  it('começa em estado de carregamento, sem dados nem erro', () => {
    listar.mockReturnValue(new Promise(() => {}));
    resumo.mockReturnValue(new Promise(() => {}));

    const { result } = renderHook(() => useLancamentos({}, 0));

    expect(result.current.carregando).toBe(true);
    expect(result.current.pagina).toBeNull();
    expect(result.current.resumo).toBeNull();
    expect(result.current.erro).toBeNull();
  });

  it('carrega página e resumo com sucesso', async () => {
    const pagina = umaPagina([umLancamento()]);
    const dadosResumo = umResumo();
    listar.mockResolvedValue(pagina);
    resumo.mockResolvedValue(dadosResumo);

    const { result } = renderHook(() => useLancamentos({}, 0));

    await waitFor(() => expect(result.current.carregando).toBe(false));
    expect(result.current.pagina).toEqual(pagina);
    expect(result.current.resumo).toEqual(dadosResumo);
    expect(result.current.erro).toBeNull();
  });

  it('envia todos os filtros à listagem, mas só o período ao resumo', async () => {
    listar.mockResolvedValue(umaPagina());
    resumo.mockResolvedValue(umResumo());
    const filtros = { tipo: 'SAIDA', categoria: 'LAZER', dataInicio: '2026-12-01', dataFim: '2026-12-09' } as const;

    const { result } = renderHook(() => useLancamentos(filtros, 3));

    await waitFor(() => expect(result.current.carregando).toBe(false));
    expect(listar).toHaveBeenCalledWith(filtros, 3, TAMANHO_PAGINA);
    expect(resumo).toHaveBeenCalledWith({ dataInicio: '2026-12-01', dataFim: '2026-12-09' });
  });

  it('expõe o ApiError recebido quando a API falha', async () => {
    const erroApi = new ApiError(500, 'ERRO_INTERNO', 'Erro interno.');
    listar.mockRejectedValue(erroApi);
    resumo.mockResolvedValue(umResumo());

    const { result } = renderHook(() => useLancamentos({}, 0));

    await waitFor(() => expect(result.current.carregando).toBe(false));
    expect(result.current.erro).toBe(erroApi);
  });

  it('converte erro genérico em ApiError de rede', async () => {
    listar.mockRejectedValue(new Error('boom'));
    resumo.mockResolvedValue(umResumo());

    const { result } = renderHook(() => useLancamentos({}, 0));

    await waitFor(() => expect(result.current.carregando).toBe(false));
    expect(result.current.erro).toBeInstanceOf(ApiError);
    expect(result.current.erro).toMatchObject({ status: 0, codigo: 'REDE' });
  });

  it('recarregar() busca os dados novamente e limpa o erro', async () => {
    listar.mockRejectedValueOnce(new ApiError(0, 'REDE', 'sem rede')).mockResolvedValue(umaPagina([umLancamento()]));
    resumo.mockResolvedValue(umResumo());

    const { result } = renderHook(() => useLancamentos({}, 0));
    await waitFor(() => expect(result.current.erro).not.toBeNull());

    act(() => result.current.recarregar());

    await waitFor(() => expect(result.current.pagina).not.toBeNull());
    expect(result.current.erro).toBeNull();
    expect(listar).toHaveBeenCalledTimes(2);
  });
});
