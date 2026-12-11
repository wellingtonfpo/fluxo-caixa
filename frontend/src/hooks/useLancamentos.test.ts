import { renderHook, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { listarLancamentos, obterResumo } from '../api/lancamentosApi';
import type { FiltrosLancamento, Lancamento, Pagina } from '../api/tipos';
import { hoje, lancamento } from '../test/dados';
import { useLancamentos } from './useLancamentos';

vi.mock('../api/lancamentosApi', () => ({
  listarLancamentos: vi.fn(),
  obterResumo: vi.fn(),
}));

function paginaDe(item: Lancamento, pagina = 0): Pagina<Lancamento> {
  return { conteudo: [item], pagina, tamanho: 10, totalElementos: 11, totalPaginas: 2 };
}

beforeEach(() => {
  vi.resetAllMocks();
  vi.mocked(obterResumo).mockResolvedValue({
    totalEntradas: 100, totalSaidas: 0, saldo: 100, porCategoria: [],
  });
});

describe('T5 · RF-02 e RF-06 carregamento no hook', () => {
  it('consulta a lista paginada e restringe o resumo ao período', async () => {
    const pagina = paginaDe(lancamento(), 1);
    vi.mocked(listarLancamentos).mockResolvedValue(pagina);
    const filtros: FiltrosLancamento = { tipo: 'ENTRADA', categoria: 'SALARIO', dataInicio: hoje };
    const { result } = renderHook(() => useLancamentos(filtros, 1));

    await waitFor(() => expect(result.current.pagina).toEqual(pagina));

    expect(listarLancamentos).toHaveBeenCalledExactlyOnceWith(expect.objectContaining(filtros), 1, 10);
    expect(obterResumo).toHaveBeenCalledExactlyOnceWith({ dataInicio: hoje, dataFim: undefined });
    expect(result.current.resumo?.saldo).toBe(100);
  });
});
