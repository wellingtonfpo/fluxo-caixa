import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { ApiError } from '../api/ApiError';
import { AGORA, HOJE } from '../test/fabricas';
import FormularioLancamento from './FormularioLancamento';

function renderizar(props: Partial<Parameters<typeof FormularioLancamento>[0]> = {}) {
  const onSubmit = props.onSubmit ?? vi.fn().mockResolvedValue(undefined);
  render(
    <FormularioLancamento
      rotuloAcessivel="Novo lançamento"
      rotuloEnvio="Registrar lançamento"
      {...props}
      onSubmit={onSubmit}
    />,
  );
  return { onSubmit, user: userEvent.setup() };
}

async function preencher(
  user: ReturnType<typeof userEvent.setup>,
  { descricao = 'Mercado', valor = '150,90', tipo = 'Saída', categoria = 'Alimentação', data = HOJE } = {},
) {
  if (descricao) await user.type(screen.getByLabelText('Descrição'), descricao);
  if (valor) await user.type(screen.getByLabelText('Valor (R$)'), valor);
  if (tipo) await user.selectOptions(screen.getByLabelText('Tipo'), tipo);
  if (categoria) await user.selectOptions(screen.getByLabelText('Categoria'), categoria);
  if (data) await user.type(screen.getByLabelText('Data'), data);
}

describe('FormularioLancamento (RF-01 / RF-07)', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(AGORA);
  });
  afterEach(() => {
    vi.useRealTimers();
  });

  it('todo campo tem label associado', () => {
    renderizar();

    for (const rotulo of ['Descrição', 'Valor (R$)', 'Tipo', 'Categoria', 'Data']) {
      expect(screen.getByLabelText(rotulo)).toBeInTheDocument();
    }
    expect(screen.getByRole('form', { name: 'Novo lançamento' })).toBeInTheDocument();
  });

  it('mostra um erro junto a cada campo inválido e não envia', async () => {
    const { onSubmit, user } = renderizar();

    await user.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    expect(screen.getByTestId('erro-descricao')).toHaveTextContent('deve ter entre 3 e 100 caracteres');
    expect(screen.getByTestId('erro-valor')).toHaveTextContent('é obrigatório');
    expect(screen.getByTestId('erro-tipo')).toHaveTextContent('é obrigatório');
    expect(screen.getByTestId('erro-categoria')).toHaveTextContent('é obrigatória');
    expect(screen.getByTestId('erro-data')).toHaveTextContent('é obrigatória');
    expect(screen.getByLabelText('Descrição')).toHaveAttribute('aria-invalid', 'true');
    expect(screen.getByLabelText('Descrição')).toHaveAccessibleDescription('deve ter entre 3 e 100 caracteres');
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('RN-02/RN-03: recusa valor zero e data futura', async () => {
    const { onSubmit, user } = renderizar();

    await preencher(user, { valor: '0', data: '2026-12-11' });
    await user.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    expect(screen.getByTestId('erro-valor')).toHaveTextContent('deve ser maior que zero');
    expect(screen.getByTestId('erro-data')).toHaveTextContent('não pode ser futura');
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('envia valores normalizados (descrição aparada e valor numérico)', async () => {
    const { onSubmit, user } = renderizar();

    await preencher(user, { descricao: '  Mercado  ', valor: '1234,5' });
    await user.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    expect(onSubmit).toHaveBeenCalledWith({
      descricao: 'Mercado',
      valor: 1234.5,
      tipo: 'SAIDA',
      categoria: 'ALIMENTACAO',
      data: HOJE,
    });
  });

  it('desabilita o botão de envio enquanto a requisição está em andamento', async () => {
    let concluir!: () => void;
    const onSubmit = vi.fn(() => new Promise<void>((resolve) => (concluir = resolve)));
    const { user } = renderizar({ onSubmit });

    await preencher(user);
    await user.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    expect(screen.getByRole('button', { name: 'Salvando…' })).toBeDisabled();
    concluir();
    expect(await screen.findByRole('button', { name: 'Registrar lançamento' })).toBeEnabled();
  });

  it('limpa o formulário após sucesso quando limparAposEnviar', async () => {
    const { user } = renderizar({ limparAposEnviar: true });

    await preencher(user);
    await user.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    await waitFor(() => expect(screen.getByLabelText('Descrição')).toHaveValue(''));
    expect(screen.getByLabelText('Valor (R$)')).toHaveValue('');
    expect(screen.getByLabelText('Tipo')).toHaveValue('');
  });

  it('mantém os dados quando limparAposEnviar não é usado (edição)', async () => {
    const { onSubmit, user } = renderizar({
      valoresIniciais: { descricao: 'Luz', valor: '80', tipo: 'SAIDA', categoria: 'MORADIA', data: HOJE },
      rotuloEnvio: 'Salvar alterações',
    });

    await user.click(screen.getByRole('button', { name: 'Salvar alterações' }));

    expect(onSubmit).toHaveBeenCalledWith(expect.objectContaining({ descricao: 'Luz', valor: 80 }));
    expect(screen.getByLabelText('Descrição')).toHaveValue('Luz');
  });

  it('mostra erros por campo e a mensagem geral quando a API recusa (400)', async () => {
    const onSubmit = vi.fn().mockRejectedValue(
      new ApiError(400, 'VALIDACAO', 'Dados inválidos.', [
        { campo: 'data', mensagem: 'não pode ser futura' },
        { campo: 'campoDesconhecido', mensagem: 'ignorado' },
      ]),
    );
    const { user } = renderizar({ onSubmit });

    await preencher(user);
    await user.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    expect(await screen.findByTestId('erro-formulario')).toHaveTextContent('Dados inválidos.');
    expect(screen.getByTestId('erro-data')).toHaveTextContent('não pode ser futura');
    expect(screen.queryByText('ignorado')).not.toBeInTheDocument();
  });

  it('mostra a mensagem recebida da API em erro de regra (422 SALDO_INSUFICIENTE)', async () => {
    const onSubmit = vi
      .fn()
      .mockRejectedValue(new ApiError(422, 'SALDO_INSUFICIENTE', 'A operação deixaria o saldo negativo.'));
    const { user } = renderizar({ onSubmit });

    await preencher(user);
    await user.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('A operação deixaria o saldo negativo.');
    expect(screen.getByLabelText('Descrição')).toHaveValue('Mercado');
  });

  it('mostra mensagem genérica para erro que não veio da API', async () => {
    const { user } = renderizar({ onSubmit: vi.fn().mockRejectedValue(new Error('boom')) });

    await preencher(user);
    await user.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    expect(await screen.findByTestId('erro-formulario')).toHaveTextContent('Erro inesperado ao salvar.');
  });

  it('botão Cancelar chama onCancelar', async () => {
    const onCancelar = vi.fn();
    const { user } = renderizar({ onCancelar });

    await user.click(screen.getByRole('button', { name: 'Cancelar' }));

    expect(onCancelar).toHaveBeenCalledTimes(1);
  });
});
