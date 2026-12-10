import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from './ApiError';
import {
  URL_BASE,
  criarLancamento,
  excluirLancamento,
  listarLancamentos,
  montarQuery,
} from './lancamentosApi';

function respostaJson(corpo: unknown, status = 200) {
  return new Response(JSON.stringify(corpo), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

afterEach(() => vi.restoreAllMocks());

describe('lancamentosApi', () => {
  describe('montarQuery', () => {
    it('devolve texto vazio quando não há parâmetros', () => {
      expect(montarQuery({})).toBe('');
    });

    it('ignora valores vazios, nulos e indefinidos e mantém o zero', () => {
      expect(montarQuery({ tipo: '', categoria: undefined, dataInicio: null, page: 0 })).toBe('?page=0');
    });
  });

  describe('requisições', () => {
    it('envia tipo, página e tamanho na URL da listagem', async () => {
      const fetchFalso = vi
        .spyOn(globalThis, 'fetch')
        .mockResolvedValue(respostaJson({ conteudo: [] }));

      await listarLancamentos({ tipo: 'SAIDA' }, 2, 10);

      expect(fetchFalso).toHaveBeenCalledWith(
        `${URL_BASE}/api/lancamentos?tipo=SAIDA&page=2&size=10`,
        expect.objectContaining({
          headers: expect.objectContaining({ 'Content-Type': 'application/json' }),
        }),
      );
    });

    it('criarLancamento usa POST e envia o corpo em JSON', async () => {
      const dados = {
        descricao: 'Salário de dezembro',
        valor: 3500,
        tipo: 'ENTRADA' as const,
        categoria: 'SALARIO' as const,
        data: '2026-12-05',
      };
      const fetchFalso = vi
        .spyOn(globalThis, 'fetch')
        .mockResolvedValue(respostaJson({ id: 1, ...dados }, 201));

      const criado = await criarLancamento(dados);

      expect(fetchFalso).toHaveBeenCalledWith(
        `${URL_BASE}/api/lancamentos`,
        expect.objectContaining({ method: 'POST', body: JSON.stringify(dados) }),
      );
      expect(criado.id).toBe(1);
    });

    it('resposta 204 resolve com undefined', async () => {
      vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response(null, { status: 204 }));

      await expect(excluirLancamento(1)).resolves.toBeUndefined();
    });
  });

  describe('erros', () => {
    it('converte erro 422 em ApiError com status, código e mensagem recebidos', async () => {
      vi.spyOn(globalThis, 'fetch').mockResolvedValue(
        respostaJson(
          { status: 422, codigo: 'SALDO_INSUFICIENTE', mensagem: 'A operação deixaria o saldo negativo.', erros: [] },
          422,
        ),
      );

      const erro = await excluirLancamento(1).catch((e: unknown) => e);

      expect(erro).toBeInstanceOf(ApiError);
      expect(erro).toMatchObject({
        status: 422,
        codigo: 'SALDO_INSUFICIENTE',
        message: 'A operação deixaria o saldo negativo.',
      });
    });

    it('preenche ApiError.erros quando o 400 traz erros por campo', async () => {
      const erros = [{ campo: 'descricao', mensagem: 'deve ter entre 3 e 100 caracteres' }];
      vi.spyOn(globalThis, 'fetch').mockResolvedValue(
        respostaJson({ status: 400, codigo: 'VALIDACAO', mensagem: 'Dados inválidos.', erros }, 400),
      );

      await expect(
        criarLancamento({
          descricao: 'ab',
          valor: 1,
          tipo: 'ENTRADA',
          categoria: 'SALARIO',
          data: '2026-12-05',
        }),
      ).rejects.toMatchObject({ status: 400, codigo: 'VALIDACAO', erros });
    });

    it('usa código ERRO_DESCONHECIDO quando o erro não vem em JSON', async () => {
      vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response('oops', { status: 500 }));

      await expect(excluirLancamento(1)).rejects.toMatchObject({
        status: 500,
        codigo: 'ERRO_DESCONHECIDO',
        message: 'Erro inesperado.',
      });
    });

    it('converte falha de rede em ApiError com código REDE', async () => {
      vi.spyOn(globalThis, 'fetch').mockRejectedValue(new TypeError('Failed to fetch'));

      await expect(excluirLancamento(1)).rejects.toMatchObject({ status: 0, codigo: 'REDE' });
    });
  });
});
