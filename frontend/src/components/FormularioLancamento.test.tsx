import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { ApiError } from '../api/ApiError';
import type { LancamentoEntrada } from '../api/tipos';
import { AGORA, HOJE } from '../test/fabricas';
import FormularioLancamento from './FormularioLancamento';

function renderizar(onSubmit = vi.fn<(d: LancamentoEntrada) => Promise<void>>().mockResolvedValue(undefined), extra = {}) {
  const usuario = userEvent.setup();
  render(
    <FormularioLancamento rotuloAcessivel="Novo lançamento" rotuloEnvio="Registrar lançamento" onSubmit={onSubmit} {...extra} />,
  );
  return { usuario, onSubmit };
}

async function preencher(usuario: ReturnType<typeof userEvent.setup>, dados: { descricao?: string; valor?: string; tipo?: string; categoria?: string; data?: string }) {
  if (dados.descricao !== undefined) await usuario.type(screen.getByLabelText('Descrição'), dados.descricao);
  if (dados.valor !== undefined) await usuario.type(screen.getByLabelText('Valor (R$)'), dados.valor);
  if (dados.tipo !== undefined) await usuario.selectOptions(screen.getByLabelText('Tipo'), dados.tipo);
  if (dados.categoria !== undefined) await usuario.selectOptions(screen.getByLabelText('Categoria'), dados.categoria);
  if (dados.data !== undefined) await usuario.type(screen.getByLabelText('Data'), dados.data);
}

const VALIDO = { descricao: '  Mercado do mês  ', valor: '250,75', tipo: 'Saída', categoria: 'Alimentação', data: HOJE };

describe('RF-07: FormularioLancamento', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(AGORA);
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('todo campo tem rótulo associado e o formulário tem nome acessível', () => {
    renderizar();

    expect(screen.getByRole('form', { name: 'Novo lançamento' })).toBeInTheDocument();
    for (const rotulo of ['Descrição', 'Valor (R$)', 'Tipo', 'Categoria', 'Data']) {
      expect(screen.getByLabelText(rotulo)).toBeInTheDocument();
    }
  });

  it('RN-01 a RN-03: envio vazio mostra um erro junto a cada campo e não chama a API', async () => {
    const { usuario, onSubmit } = renderizar();

    await usuario.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    expect(screen.getByTestId('erro-descricao')).toHaveTextContent('deve ter entre 3 e 100 caracteres');
    expect(screen.getByTestId('erro-valor')).toHaveTextContent('é obrigatório');
    expect(screen.getByTestId('erro-tipo')).toHaveTextContent('é obrigatório');
    expect(screen.getByTestId('erro-categoria')).toHaveTextContent('é obrigatória');
    expect(screen.getByTestId('erro-data')).toHaveTextContent('é obrigatória');
    expect(screen.getByLabelText('Descrição')).toHaveAttribute('aria-invalid', 'true');
    expect(screen.getByLabelText('Descrição')).toHaveAccessibleDescription('deve ter entre 3 e 100 caracteres');
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('RN-02: valor menor ou igual a zero mostra erro no campo valor', async () => {
    const { usuario, onSubmit } = renderizar();

    await preencher(usuario, { ...VALIDO, valor: '0' });
    await usuario.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    expect(screen.getByTestId('erro-valor')).toHaveTextContent('deve ser maior que zero');
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('RN-03: data futura mostra erro no campo data', async () => {
    const { usuario, onSubmit } = renderizar();

    await preencher(usuario, { ...VALIDO, data: '2026-12-11' });
    await usuario.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    expect(screen.getByTestId('erro-data')).toHaveTextContent('não pode ser futura');
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('RN-01/RN-02: envia os valores normalizados (descrição aparada, valor numérico)', async () => {
    const { usuario, onSubmit } = renderizar();

    await preencher(usuario, VALIDO);
    await usuario.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    expect(onSubmit).toHaveBeenCalledWith({
      descricao: 'Mercado do mês',
      valor: 250.75,
      tipo: 'SAIDA',
      categoria: 'ALIMENTACAO',
      data: HOJE,
    });
  });

  it('desabilita o botão de envio enquanto a requisição está em andamento', async () => {
    let concluir: () => void = () => {};
    const onSubmit = vi.fn(() => new Promise<void>((resolve) => { concluir = resolve; }));
    const { usuario } = renderizar(onSubmit);

    await preencher(usuario, VALIDO);
    await usuario.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    expect(screen.getByRole('button', { name: 'Salvando…' })).toBeDisabled();
    concluir();
    expect(await screen.findByRole('button', { name: 'Registrar lançamento' })).toBeEnabled();
  });

  it('limpa os campos depois de um envio bem-sucedido quando limparAposEnviar está ligado', async () => {
    const { usuario } = renderizar(undefined, { limparAposEnviar: true });

    await preencher(usuario, VALIDO);
    await usuario.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    await waitFor(() => expect(screen.getByLabelText('Descrição')).toHaveValue(''));
    expect(screen.getByLabelText('Valor (R$)')).toHaveValue('');
    expect(screen.getByLabelText('Tipo')).toHaveValue('');
  });

  it('mantém os campos preenchidos quando limparAposEnviar está desligado', async () => {
    const { usuario, onSubmit } = renderizar();

    await preencher(usuario, VALIDO);
    await usuario.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    await waitFor(() => expect(onSubmit).toHaveBeenCalled());
    expect(screen.getByLabelText('Descrição')).toHaveValue('  Mercado do mês  ');
  });

  it('erro 400 da API aparece nos campos e no alerta do formulário', async () => {
    const onSubmit = vi.fn().mockRejectedValue(
      new ApiError(400, 'VALIDACAO', 'Dados inválidos.', [
        { campo: 'data', mensagem: 'não pode ser futura' },
        { campo: 'inexistente', mensagem: 'ignorado' },
      ]),
    );
    const { usuario } = renderizar(onSubmit);

    await preencher(usuario, VALIDO);
    await usuario.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    expect(await screen.findByTestId('erro-data')).toHaveTextContent('não pode ser futura');
    expect(screen.getByRole('alert')).toHaveTextContent('Dados inválidos.');
    expect(screen.getByLabelText('Descrição')).toHaveValue('  Mercado do mês  ');
  });

  it('RN-04: erro 422 da API mostra a mensagem recebida', async () => {
    const onSubmit = vi.fn().mockRejectedValue(
      new ApiError(422, 'SALDO_INSUFICIENTE', 'A operação deixaria o saldo negativo.'),
    );
    const { usuario } = renderizar(onSubmit);

    await preencher(usuario, VALIDO);
    await usuario.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    expect(await screen.findByTestId('erro-formulario')).toHaveTextContent('A operação deixaria o saldo negativo.');
  });

  it('erro que não é da API mostra mensagem genérica', async () => {
    const onSubmit = vi.fn().mockRejectedValue(new Error('boom'));
    const { usuario } = renderizar(onSubmit);

    await preencher(usuario, VALIDO);
    await usuario.click(screen.getByRole('button', { name: 'Registrar lançamento' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Erro inesperado ao salvar.');
  });

  it('na edição, começa com os valores iniciais e oferece Cancelar', async () => {
    const onCancelar = vi.fn();
    const usuario = userEvent.setup();
    render(
      <FormularioLancamento
        rotuloAcessivel="Editar lançamento"
        rotuloEnvio="Salvar alterações"
        onSubmit={vi.fn()}
        onCancelar={onCancelar}
        valoresIniciais={{ descricao: 'Aluguel', valor: '1200', tipo: 'SAIDA', categoria: 'MORADIA', data: HOJE }}
      />,
    );

    expect(screen.getByLabelText('Descrição')).toHaveValue('Aluguel');
    expect(screen.getByLabelText('Categoria')).toHaveValue('MORADIA');
    await usuario.click(screen.getByRole('button', { name: 'Cancelar' }));
    expect(onCancelar).toHaveBeenCalledOnce();
  });

  it('pode ser enviado só pelo teclado', async () => {
    const { usuario, onSubmit } = renderizar();

    await preencher(usuario, VALIDO);
    await usuario.type(screen.getByLabelText('Descrição'), '{Enter}');

    expect(onSubmit).toHaveBeenCalledOnce();
  });
});
