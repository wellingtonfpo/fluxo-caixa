import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { ApiError } from '../api/ApiError';
import type { LancamentoEntrada } from '../api/tipos';
import { diasAtras, valoresValidos } from '../test/builders';
import FormularioLancamento from './FormularioLancamento';

type Props = Parameters<typeof FormularioLancamento>[0];

function renderizar(sobrescritas: Partial<Props> = {}) {
  const onSubmit = vi.fn<(dados: LancamentoEntrada) => Promise<void>>().mockResolvedValue(undefined);
  const props: Props = {
    rotuloAcessivel: 'Novo lançamento',
    rotuloEnvio: 'Registrar lançamento',
    onSubmit,
    ...sobrescritas,
  };
  render(<FormularioLancamento {...props} />);
  return props;
}

async function preencher(
  usuario: ReturnType<typeof userEvent.setup>,
  campos: { descricao?: string; valor?: string; tipo?: string; categoria?: string; data?: string },
) {
  if (campos.descricao !== undefined) await usuario.type(screen.getByLabelText('Descrição'), campos.descricao);
  if (campos.valor !== undefined) await usuario.type(screen.getByLabelText('Valor (R$)'), campos.valor);
  if (campos.tipo) await usuario.selectOptions(screen.getByLabelText('Tipo'), campos.tipo);
  if (campos.categoria) await usuario.selectOptions(screen.getByLabelText('Categoria'), campos.categoria);
  if (campos.data) fireEvent.change(screen.getByLabelText('Data'), { target: { value: campos.data } });
}

const COMPLETO = { descricao: 'Venda de bolo', valor: '100,50', tipo: 'ENTRADA', categoria: 'VENDAS', data: diasAtras(0) };

describe('FormularioLancamento', () => {
  it('bloqueia o envio e mostra um erro por campo quando está vazio', async () => {
    const props = renderizar();

    await userEvent.setup().click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    for (const campo of ['descricao', 'valor', 'tipo', 'categoria', 'data']) {
      expect(screen.getByTestId('erro-' + campo)).toBeInTheDocument();
    }
    expect(props.onSubmit).not.toHaveBeenCalled();
  });

  it('marca o campo inválido com aria-invalid e liga o erro via aria-describedby', async () => {
    renderizar();

    await userEvent.setup().click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    const descricao = screen.getByLabelText('Descrição');
    expect(descricao).toHaveAttribute('aria-invalid', 'true');
    expect(descricao).toHaveAccessibleDescription(screen.getByTestId('erro-descricao').textContent ?? '');
  });

  it('recusa valor com 3 casas decimais', async () => {
    const props = renderizar();
    const usuario = userEvent.setup();

    await preencher(usuario, { ...COMPLETO, valor: '10,999' });
    await usuario.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    expect(screen.getByTestId('erro-valor')).toHaveTextContent('até 2 casas decimais');
    expect(props.onSubmit).not.toHaveBeenCalled();
  });

  it('normaliza os dados no envio (trim, vírgula decimal e número)', async () => {
    const props = renderizar();
    const usuario = userEvent.setup();

    await preencher(usuario, { ...COMPLETO, descricao: '  Venda de bolo  ', valor: '10,5' });
    await usuario.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    await waitFor(() => expect(props.onSubmit).toHaveBeenCalledTimes(1));
    expect(props.onSubmit).toHaveBeenCalledWith({
      descricao: 'Venda de bolo',
      valor: 10.5,
      tipo: 'ENTRADA',
      categoria: 'VENDAS',
      data: COMPLETO.data,
    });
  });

  it('desabilita o botão e mostra "Salvando…" enquanto a requisição está pendente', async () => {
    let concluir: () => void = () => {};
    const pendente = new Promise<void>((resolve) => {
      concluir = resolve;
    });
    renderizar({ onSubmit: vi.fn().mockReturnValue(pendente) });
    const usuario = userEvent.setup();

    await preencher(usuario, COMPLETO);
    await usuario.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    const botao = await screen.findByRole('button', { name: 'Salvando…' });
    expect(botao).toBeDisabled();

    concluir();
    await waitFor(() => expect(screen.getByRole('button', { name: 'Registrar lançamento' })).toBeEnabled());
  });

  it('limpa os campos após um envio bem-sucedido quando limparAposEnviar=true', async () => {
    renderizar({ limparAposEnviar: true });
    const usuario = userEvent.setup();

    await preencher(usuario, COMPLETO);
    await usuario.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    await waitFor(() => expect(screen.getByLabelText('Descrição')).toHaveValue(''));
    expect(screen.getByLabelText('Valor (R$)')).toHaveValue('');
    expect(screen.getByLabelText('Tipo')).toHaveValue('');
    expect(screen.getByLabelText('Data')).toHaveValue('');
  });

  it('mantém os campos após o envio quando limparAposEnviar não é informado', async () => {
    const props = renderizar();
    const usuario = userEvent.setup();

    await preencher(usuario, COMPLETO);
    await usuario.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    await waitFor(() => expect(props.onSubmit).toHaveBeenCalled());
    expect(screen.getByLabelText('Descrição')).toHaveValue('Venda de bolo');
  });

  it('modo edição: parte dos valores iniciais e oferece Cancelar', async () => {
    const onCancelar = vi.fn();
    renderizar({
      rotuloAcessivel: 'Editar lançamento',
      rotuloEnvio: 'Salvar alterações',
      valoresIniciais: valoresValidos({ descricao: 'Aluguel', valor: '800', tipo: 'SAIDA', categoria: 'MORADIA' }),
      onCancelar,
    });

    expect(screen.getByLabelText('Descrição')).toHaveValue('Aluguel');
    expect(screen.getByLabelText('Valor (R$)')).toHaveValue('800');
    expect(screen.getByLabelText('Tipo')).toHaveValue('SAIDA');
    expect(screen.getByLabelText('Categoria')).toHaveValue('MORADIA');

    await userEvent.setup().click(screen.getByRole('button', { name: 'Cancelar' }));
    expect(onCancelar).toHaveBeenCalledTimes(1);
  });

  it('não mostra o botão Cancelar quando onCancelar não é informado', () => {
    renderizar();

    expect(screen.queryByRole('button', { name: 'Cancelar' })).not.toBeInTheDocument();
  });

  it('mapeia os erros por campo de uma ApiError e mostra a mensagem geral', async () => {
    const erro = new ApiError(400, 'VALIDACAO', 'Dados inválidos.', [
      { campo: 'descricao', mensagem: 'tamanho inválido no servidor' },
      { campo: 'campoDesconhecido', mensagem: 'ignorado' },
    ]);
    renderizar({ onSubmit: vi.fn().mockRejectedValue(erro) });
    const usuario = userEvent.setup();

    await preencher(usuario, COMPLETO);
    await usuario.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    expect(await screen.findByTestId('erro-descricao')).toHaveTextContent('tamanho inválido no servidor');
    expect(screen.getByTestId('erro-formulario')).toHaveTextContent('Dados inválidos.');
    expect(screen.queryByTestId('erro-valor')).not.toBeInTheDocument();
    expect(screen.getByRole('alert')).toBeInTheDocument();
  });

  it('exibe a mensagem de uma ApiError sem erros por campo (ex.: saldo insuficiente)', async () => {
    renderizar({ onSubmit: vi.fn().mockRejectedValue(new ApiError(422, 'SALDO_INSUFICIENTE', 'Saldo insuficiente.')) });
    const usuario = userEvent.setup();

    await preencher(usuario, COMPLETO);
    await usuario.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    expect(await screen.findByTestId('erro-formulario')).toHaveTextContent('Saldo insuficiente.');
    expect(screen.queryByTestId('erro-descricao')).not.toBeInTheDocument();
  });

  it('usa mensagem genérica para erros que não são ApiError', async () => {
    renderizar({ onSubmit: vi.fn().mockRejectedValue(new Error('boom')) });
    const usuario = userEvent.setup();

    await preencher(usuario, COMPLETO);
    await usuario.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    expect(await screen.findByTestId('erro-formulario')).toHaveTextContent('Erro inesperado ao salvar.');
  });
});
