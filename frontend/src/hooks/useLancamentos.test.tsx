import { act, renderHook, waitFor } from '@testing-library/react';
import { ApiError } from '../api/ApiError';
import { listarLancamentos, obterResumo } from '../api/lancamentosApi';
import { umaPagina, umLancamento, umResumo } from '../test/fabricas';
import { TAMANHO_PAGINA, useLancamentos } from './useLancamentos';

vi.mock('../api/lancamentosApi', () => ({
  listarLancamentos: vi.fn(),
  obterResumo: vi.fn(),
}));

const listar = vi.mocked(listarLancamentos);
const resumir = vi.mocked(obterResumo);

describe('RF-02/RF-06: useLancamentos', () => {
  beforeEach(() => {
    listar.mockReset();
    resumir.mockReset();
  });

  it('começa carregando e depois entrega a página e o resumo', async () => {
    const pagina = umaPagina([umLancamento()]);
    const resumo = umResumo({ saldo: 3500 });
    listar.mockResolvedValue(pagina);
    resumir.mockResolvedValue(resumo);

    const { result } = renderHook(() => useLancamentos({}, 0));

    expect(result.current.carregando).toBe(true);
    await waitFor(() => expect(result.current.carregando).toBe(false));
    expect(result.current.pagina).toEqual(pagina);
    expect(result.current.resumo).toEqual(resumo);
    expect(result.current.erro).toBeNull();
  });

  it('a lista recebe todos os filtros e o resumo recebe apenas o período', async () => {
    listar.mockResolvedValue(umaPagina([]));
    resumir.mockResolvedValue(umResumo());
    const filtros = { tipo: 'SAIDA' as const, categoria: 'LAZER' as const, dataInicio: '2026-12-01', dataFim: '2026-12-31' };

    renderHook(() => useLancamentos(filtros, 2));

    await waitFor(() => expect(listar).toHaveBeenCalledWith(filtros, 2, TAMANHO_PAGINA));
    expect(resumir).toHaveBeenCalledWith({ dataInicio: '2026-12-01', dataFim: '2026-12-31' });
  });

  it('expõe o ApiError quando a API falha', async () => {
    const erro = new ApiError(0, 'REDE', 'Não foi possível conectar ao servidor.');
    listar.mockRejectedValue(erro);
    resumir.mockResolvedValue(umResumo());

    const { result } = renderHook(() => useLancamentos({}, 0));

    await waitFor(() => expect(result.current.erro).toBe(erro));
    expect(result.current.carregando).toBe(false);
  });

  it('converte erro desconhecido em ApiError de rede', async () => {
    listar.mockRejectedValue(new Error('qualquer'));
    resumir.mockResolvedValue(umResumo());

    const { result } = renderHook(() => useLancamentos({}, 0));

    await waitFor(() => expect(result.current.erro).toBeInstanceOf(ApiError));
    expect(result.current.erro?.codigo).toBe('REDE');
  });

  it('recarregar busca os dados de novo', async () => {
    listar.mockResolvedValue(umaPagina([]));
    resumir.mockResolvedValue(umResumo());
    const { result } = renderHook(() => useLancamentos({}, 0));
    await waitFor(() => expect(result.current.carregando).toBe(false));

    act(() => result.current.recarregar());

    await waitFor(() => expect(listar).toHaveBeenCalledTimes(2));
  });

  it('ignora a resposta de uma busca antiga quando os filtros mudam antes dela chegar', async () => {
    let responderAntiga: (p: ReturnType<typeof umaPagina>) => void = () => {};
    listar
      .mockImplementationOnce(() => new Promise((resolve) => { responderAntiga = resolve; }))
      .mockResolvedValueOnce(umaPagina([umLancamento({ descricao: 'Nova' })]));
    resumir.mockResolvedValue(umResumo());

    const { result, rerender } = renderHook(({ pagina }) => useLancamentos({}, pagina), { initialProps: { pagina: 0 } });
    rerender({ pagina: 1 });
    await waitFor(() => expect(result.current.pagina?.conteudo[0].descricao).toBe('Nova'));

    await act(async () => responderAntiga(umaPagina([umLancamento({ descricao: 'Antiga' })])));

    expect(result.current.pagina?.conteudo[0].descricao).toBe('Nova');
  });
});
