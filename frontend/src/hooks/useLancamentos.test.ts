import { act, renderHook, waitFor } from '@testing-library/react';
import { ApiError } from '../api/ApiError';
import * as api from '../api/lancamentosApi';
import { umLancamento, umResumo, umaPagina } from '../test/fabricas';
import { useLancamentos } from './useLancamentos';

vi.mock('../api/lancamentosApi');

const listar = vi.mocked(api.listarLancamentos);
const resumir = vi.mocked(api.obterResumo);

describe('useLancamentos', () => {
  beforeEach(() => {
    listar.mockReset();
    resumir.mockReset();
  });

  it('começa carregando e depois entrega página e resumo', async () => {
    const pagina = umaPagina([umLancamento()]);
    listar.mockResolvedValue(pagina);
    resumir.mockResolvedValue(umResumo({ saldo: 10 }));

    const { result } = renderHook(() => useLancamentos({}, 0));

    expect(result.current.carregando).toBe(true);
    await waitFor(() => expect(result.current.carregando).toBe(false));
    expect(result.current.pagina).toEqual(pagina);
    expect(result.current.resumo?.saldo).toBe(10);
    expect(result.current.erro).toBeNull();
  });

  it('a lista recebe todos os filtros e o resumo apenas o período', async () => {
    listar.mockResolvedValue(umaPagina([]));
    resumir.mockResolvedValue(umResumo());
    const filtros = { tipo: 'SAIDA', categoria: 'LAZER', dataInicio: '2026-12-01', dataFim: '2026-12-10' } as const;

    renderHook(() => useLancamentos(filtros, 2));

    await waitFor(() => expect(listar).toHaveBeenCalled());
    expect(listar).toHaveBeenCalledWith(filtros, 2, 10);
    expect(resumir).toHaveBeenCalledWith({ dataInicio: '2026-12-01', dataFim: '2026-12-10' });
  });

  it('expõe o erro da API e recarregar busca de novo', async () => {
    listar.mockRejectedValueOnce(new ApiError(0, 'REDE', 'Não foi possível conectar ao servidor.'));
    resumir.mockResolvedValue(umResumo());

    const { result } = renderHook(() => useLancamentos({}, 0));
    await waitFor(() => expect(result.current.erro?.codigo).toBe('REDE'));

    listar.mockResolvedValue(umaPagina([umLancamento()]));
    act(() => result.current.recarregar());

    await waitFor(() => expect(result.current.pagina?.conteudo).toHaveLength(1));
    expect(result.current.erro).toBeNull();
    expect(listar).toHaveBeenCalledTimes(2);
  });

  it('converte erro desconhecido em ApiError de rede', async () => {
    listar.mockRejectedValue(new TypeError('falhou'));
    resumir.mockResolvedValue(umResumo());

    const { result } = renderHook(() => useLancamentos({}, 0));

    await waitFor(() => expect(result.current.erro).toBeInstanceOf(ApiError));
    expect(result.current.erro?.codigo).toBe('REDE');
  });
});
