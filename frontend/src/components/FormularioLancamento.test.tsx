import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { ApiError } from '../api/ApiError';
import type { LancamentoEntrada } from '../api/tipos';
import FormularioLancamento from './FormularioLancamento';

type Usuario = ReturnType<typeof userEvent.setup>;

function renderizar(onSubmit: (dados: LancamentoEntrada) => Promise<void> = vi.fn().mockResolvedValue(undefined)) {
  render(
    <FormularioLancamento
      rotuloAcessivel="Novo lançamento"
      rotuloEnvio="Registrar lançamento"
      onSubmit={onSubmit}
      limparAposEnviar
    />,
  );
  return { onSubmit, user: userEvent.setup() };
}

async function preencherValido(user: Usuario, sobrescrever: { valor?: string; data?: string } = {}) {
  await user.type(screen.getByLabelText('Descrição'), '  Mercado  ');
  await user.type(screen.getByLabelText('Valor (R$)'), sobrescrever.valor ?? '10,50');
  await user.selectOptions(screen.getByLabelText('Tipo'), 'SAIDA');
  await user.selectOptions(screen.getByLabelText('Categoria'), 'ALIMENTACAO');
  await user.type(screen.getByLabelText('Data'), sobrescrever.data ?? '2024-05-10');
}

const enviar = (user: Usuario) => user.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

describe('RF-07 / RN-01..RN-03: formulário de lançamento', () => {
  it('mostra erro em cada campo e não envia quando o formulário está vazio', async () => {
    const { onSubmit, user } = renderizar();

    await enviar(user);

    expect(screen.getByTestId('erro-descricao')).toHaveTextContent('deve ter entre 3 e 100 caracteres');
    expect(screen.getByTestId('erro-valor')).toHaveTextContent('é obrigatório');
    expect(screen.getByTestId('erro-tipo')).toHaveTextContent('é obrigatório');
    expect(screen.getByTestId('erro-categoria')).toHaveTextContent('é obrigatória');
    expect(screen.getByTestId('erro-data')).toHaveTextContent('é obrigatória');
    expect(screen.getByLabelText('Descrição')).toHaveAttribute('aria-invalid', 'true');
    expect(screen.getByLabelText('Valor (R$)')).toHaveAttribute('aria-invalid', 'true');
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('RN-02: rejeita valor zero', async () => {
    const { onSubmit, user } = renderizar();
    await preencherValido(user, { valor: '0' });

    await enviar(user);

    expect(screen.getByTestId('erro-valor')).toHaveTextContent('deve ser maior que zero');
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('RN-02: rejeita valor com mais de 2 casas decimais (10,999 não é arredondado)', async () => {
    const { onSubmit, user } = renderizar();
    await preencherValido(user, { valor: '10,999' });

    await enviar(user);

    expect(screen.getByTestId('erro-valor')).toHaveTextContent('informe um número com até 2 casas decimais');
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('RN-03: rejeita data futura', async () => {
    const { onSubmit, user } = renderizar();
    await preencherValido(user, { data: '2999-01-01' });

    await enviar(user);

    expect(screen.getByTestId('erro-data')).toHaveTextContent('não pode ser futura');
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('envia os valores normalizados (descrição aparada e valor numérico)', async () => {
    const { onSubmit, user } = renderizar();
    await preencherValido(user);

    await enviar(user);

    expect(onSubmit).toHaveBeenCalledWith({
      descricao: 'Mercado',
      valor: 10.5,
      tipo: 'SAIDA',
      categoria: 'ALIMENTACAO',
      data: '2024-05-10',
    });
  });

  it('desabilita o botão enquanto a requisição está em andamento', async () => {
    const { user } = renderizar(vi.fn(() => new Promise<void>(() => {}))); // promessa que nunca termina
    await preencherValido(user);

    await enviar(user);

    expect(screen.getByRole('button', { name: 'Salvando…' })).toBeDisabled();
  });

  it('com limparAposEnviar, os campos voltam vazios depois do sucesso', async () => {
    const { user } = renderizar();
    await preencherValido(user);

    await enviar(user);

    await waitFor(() => expect(screen.getByLabelText('Descrição')).toHaveValue(''));
    expect(screen.getByLabelText('Valor (R$)')).toHaveValue('');
    expect(screen.getByLabelText('Tipo')).toHaveValue('');
    expect(screen.getByLabelText('Categoria')).toHaveValue('');
    expect(screen.getByLabelText('Data')).toHaveValue('');
  });

  it('erro 400 da API: mostra a mensagem no campo e o erro geral do formulário', async () => {
    const recusa = vi.fn().mockRejectedValue(
      new ApiError(400, 'VALIDACAO', 'Dados inválidos.', [{ campo: 'data', mensagem: 'não pode ser futura' }]),
    );
    const { user } = renderizar(recusa);
    await preencherValido(user);

    await enviar(user);

    expect(await screen.findByTestId('erro-data')).toHaveTextContent('não pode ser futura');
    expect(screen.getByTestId('erro-formulario')).toHaveTextContent('Dados inválidos.');
    // os dados digitados não são apagados quando a API recusa
    expect(screen.getByLabelText('Descrição')).toHaveValue('  Mercado  ');
  });

  it('RN-04: erro 422 SALDO_INSUFICIENTE aparece como alerta com a mensagem recebida', async () => {
    const recusa = vi
      .fn()
      .mockRejectedValue(new ApiError(422, 'SALDO_INSUFICIENTE', 'A operação deixaria o saldo negativo.'));
    const { user } = renderizar(recusa);
    await preencherValido(user);

    await enviar(user);

    expect(await screen.findByRole('alert')).toHaveTextContent('A operação deixaria o saldo negativo.');
  });
});
