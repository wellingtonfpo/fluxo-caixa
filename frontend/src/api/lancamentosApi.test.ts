import { ApiError } from './ApiError';
import { excluirLancamento, montarQuery, obterResumo } from './lancamentosApi';

describe('montarQuery', () => {
  it('ignora valores vazios, nulos e indefinidos', () => {
    expect(montarQuery({ tipo: '', categoria: undefined, dataInicio: null, page: 0, size: 10 })).toBe('?page=0&size=10');
  });

  it('devolve texto vazio sem parâmetros', () => {
    expect(montarQuery({ tipo: '' })).toBe('');
  });
});

describe('requisitar (via funções públicas, com fetch simulado)', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('transforma falha de rede em ApiError com status 0 e código REDE', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')));

    await expect(obterResumo()).rejects.toMatchObject({ status: 0, codigo: 'REDE' });
  });

  it('usa mensagem padrão quando o erro não tem corpo JSON', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('<html>', { status: 502 })));

    const erro = await obterResumo().catch((e: unknown) => e);

    expect(erro).toBeInstanceOf(ApiError);
    expect(erro).toMatchObject({ status: 502, codigo: 'ERRO_DESCONHECIDO', message: 'Erro inesperado.' });
  });

  it('DELETE com 204 resolve sem corpo', async () => {
    const fetchFalso = vi.fn().mockResolvedValue(new Response(null, { status: 204 }));
    vi.stubGlobal('fetch', fetchFalso);

    await expect(excluirLancamento(7)).resolves.toBeUndefined();
    expect(fetchFalso).toHaveBeenCalledWith('http://localhost:8080/api/lancamentos/7', expect.objectContaining({ method: 'DELETE' }));
  });
});
