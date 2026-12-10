import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import App from '../App';
import { criarApiFake, servidor } from '../test/apiFake';
import { AGORA, HOJE, umLancamento } from '../test/fabricas';

/**
 * T6: a página inteira (componentes, hook e cliente HTTP reais) contra a API simulada pelo MSW,
 * com handlers que guardam estado. Só o relógio do navegador é fixado (Date = 10/12/2026).
 */

const NBSP = ' ';
const reais = (texto: string) => `R$${NBSP}${texto}`;

let api: ReturnType<typeof criarApiFake>;

function iniciar(lancamentos = [umLancamento({ id: 1, descricao: 'Salário', valor: 1000 })]) {
  api = criarApiFake(lancamentos);
  servidor.use(...api.handlers);
  const usuario = userEvent.setup();
  render(<App />);
  return usuario;
}

async function esperarLista() {
  await waitFor(() => expect(screen.queryByRole('status')).not.toBeInTheDocument());
}

function linhas() {
  return screen.queryAllByTestId('linha-lancamento');
}

function descricoes() {
  return linhas().map((l) => within(l).getAllByRole('cell')[1].textContent);
}

function formularioNovo() {
  return within(screen.getByRole('form', { name: 'Novo lançamento' }));
}

async function registrar(
  usuario: ReturnType<typeof userEvent.setup>,
  dados: { descricao: string; valor: string; tipo: string; categoria: string; data?: string },
) {
  const form = formularioNovo();
  await usuario.type(form.getByLabelText('Descrição'), dados.descricao);
  await usuario.type(form.getByLabelText('Valor (R$)'), dados.valor);
  await usuario.selectOptions(form.getByLabelText('Tipo'), dados.tipo);
  await usuario.selectOptions(form.getByLabelText('Categoria'), dados.categoria);
  await usuario.type(form.getByLabelText('Data'), dados.data ?? HOJE);
  await usuario.click(form.getByRole('button', { name: 'Registrar lançamento' }));
}

beforeAll(() => servidor.listen({ onUnhandledFrame: 'error' }));
beforeEach(() => {
  vi.useFakeTimers({ toFake: ['Date'] });
  vi.setSystemTime(AGORA);
});
afterEach(() => {
  servidor.resetHandlers();
  vi.useRealTimers();
});
afterAll(() => servidor.close());

describe('RF-07: página de lançamentos integrada à API simulada', () => {
  it('RF-02: mostra "Carregando…" e depois a lista e o resumo', async () => {
    iniciar([
      umLancamento({ id: 1, descricao: 'Salário', valor: 3500, data: '2026-12-05' }),
      umLancamento({ id: 2, descricao: 'Aluguel', valor: 1200.5, tipo: 'SAIDA', categoria: 'MORADIA', data: '2026-12-06' }),
    ]);

    expect(screen.getByRole('status')).toHaveTextContent('Carregando…');
    await esperarLista();

    expect(descricoes()).toEqual(['Aluguel', 'Salário']);
    expect(screen.getByTestId('valor-entradas').textContent).toBe(reais('3.500,00'));
    expect(screen.getByTestId('valor-saidas').textContent).toBe(reais('1.200,50'));
    expect(screen.getByTestId('valor-saldo').textContent).toBe(reais('2.299,50'));
  });

  it('mostra "Nenhum lançamento encontrado." quando não há dados', async () => {
    iniciar([]);
    await esperarLista();

    expect(screen.getByText('Nenhum lançamento encontrado.')).toBeInTheDocument();
    expect(screen.getByTestId('valor-saldo').textContent).toBe(reais('0,00'));
  });

  it('RF-01: criar com sucesso limpa o formulário e atualiza lista e resumo', async () => {
    const usuario = iniciar();
    await esperarLista();

    await registrar(usuario, { descricao: 'Mercado', valor: '250,75', tipo: 'Saída', categoria: 'Alimentação' });

    expect(await screen.findByTestId('mensagem-sucesso')).toHaveTextContent('Lançamento registrado com sucesso.');
    await waitFor(() => expect(descricoes()).toEqual(['Mercado', 'Salário']));
    expect(screen.getByTestId('valor-saldo').textContent).toBe(reais('749,25'));
    expect(formularioNovo().getByLabelText('Descrição')).toHaveValue('');
    expect(api.lancamentos().at(-1)).toMatchObject({ descricao: 'Mercado', valor: 250.75, tipo: 'SAIDA' });
  });

  it('RN-01 a RN-03: erro 400 da API mostra a mensagem em cada campo', async () => {
    const usuario = iniciar();
    await esperarLista();
    servidor.use(
      http.post(api.api(''), () =>
        api.erro(400, 'VALIDACAO', 'Dados inválidos.', [
          { campo: 'data', mensagem: 'não pode ser futura' },
          { campo: 'descricao', mensagem: 'deve ter entre 3 e 100 caracteres' },
        ]),
      ),
    );

    await registrar(usuario, { descricao: 'Bônus', valor: '10', tipo: 'Entrada', categoria: 'Outros' });

    expect(await screen.findByTestId('erro-data')).toHaveTextContent('não pode ser futura');
    expect(screen.getByTestId('erro-descricao')).toHaveTextContent('deve ter entre 3 e 100 caracteres');
    expect(screen.getByTestId('erro-formulario')).toHaveTextContent('Dados inválidos.');
    expect(descricoes()).toEqual(['Salário']);
  });

  it('RN-04: saída maior que o saldo mostra SALDO_INSUFICIENTE e não altera a lista', async () => {
    const usuario = iniciar();
    await esperarLista();

    await registrar(usuario, { descricao: 'Viagem', valor: '1000,01', tipo: 'Saída', categoria: 'Lazer' });

    expect(await screen.findByTestId('erro-formulario')).toHaveTextContent('A operação deixaria o saldo negativo.');
    expect(descricoes()).toEqual(['Salário']);
    expect(api.lancamentos()).toHaveLength(1);
  });

  it('falha de rede mostra alerta e "Tentar novamente" recarrega a lista', async () => {
    api = criarApiFake([umLancamento({ id: 1, descricao: 'Salário' })]);
    servidor.use(http.get(api.api(''), () => HttpResponse.error(), { once: true }), ...api.handlers);
    const usuario = userEvent.setup();
    render(<App />);

    const alerta = await screen.findByRole('alert');
    expect(alerta).toHaveTextContent('Não foi possível carregar os lançamentos.');

    await usuario.click(within(alerta).getByRole('button', { name: 'Tentar novamente' }));

    await waitFor(() => expect(descricoes()).toEqual(['Salário']));
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('RF-02: filtros enviam os parâmetros à listagem e só o período ao resumo', async () => {
    const usuario = iniciar([
      umLancamento({ id: 1, descricao: 'Salário', valor: 3000, data: '2026-12-01' }),
      umLancamento({ id: 2, descricao: 'Aluguel', valor: 1000, tipo: 'SAIDA', categoria: 'MORADIA', data: '2026-12-05' }),
      umLancamento({ id: 3, descricao: 'Cinema', valor: 50, tipo: 'SAIDA', categoria: 'LAZER', data: '2026-12-09' }),
    ]);
    await esperarLista();
    const filtros = within(screen.getByRole('form', { name: 'Filtros' }));

    await usuario.selectOptions(filtros.getByLabelText('Filtrar por tipo'), 'Saída');
    await usuario.type(filtros.getByLabelText('Data inicial'), '2026-12-02');
    await usuario.type(filtros.getByLabelText('Data final'), '2026-12-06');

    await waitFor(() => expect(descricoes()).toEqual(['Aluguel']));
    const listagem = api.listagens().at(-1)!;
    expect(listagem.searchParams.get('tipo')).toBe('SAIDA');
    expect(listagem.searchParams.get('dataInicio')).toBe('2026-12-02');
    expect(listagem.searchParams.get('dataFim')).toBe('2026-12-06');
    expect(listagem.searchParams.get('page')).toBe('0');
    const resumo = api.resumos().at(-1)!;
    expect(resumo.searchParams.get('tipo')).toBeNull();
    expect(resumo.searchParams.get('dataInicio')).toBe('2026-12-02');
    expect(screen.getByTestId('valor-saldo').textContent).toBe(`-${reais('1.000,00')}`);
    expect(screen.getByTestId('cartao-saldo')).toHaveClass('negativo');
  });

  it('RF-02: "Limpar filtros" volta a listar tudo sem parâmetros de filtro', async () => {
    const usuario = iniciar([
      umLancamento({ id: 1, descricao: 'Salário', valor: 3000 }),
      umLancamento({ id: 2, descricao: 'Aluguel', valor: 1000, tipo: 'SAIDA', categoria: 'MORADIA' }),
    ]);
    await esperarLista();
    const filtros = within(screen.getByRole('form', { name: 'Filtros' }));
    await usuario.selectOptions(filtros.getByLabelText('Filtrar por categoria'), 'Moradia');
    await waitFor(() => expect(descricoes()).toEqual(['Aluguel']));

    await usuario.click(filtros.getByRole('button', { name: 'Limpar filtros' }));

    await waitFor(() => expect(descricoes()).toEqual(['Aluguel', 'Salário']));
    expect(api.listagens().at(-1)!.searchParams.has('categoria')).toBe(false);
  });

  it('RN-07: paginação navega entre as páginas pedindo page à API', async () => {
    const muitos = Array.from({ length: 11 }, (_, i) =>
      umLancamento({ id: i + 1, descricao: `Venda ${i + 1}`, valor: 10, categoria: 'VENDAS', data: '2026-12-05' }),
    );
    const usuario = iniciar(muitos);
    await esperarLista();
    const paginacao = within(screen.getByRole('navigation', { name: 'Paginação' }));

    expect(linhas()).toHaveLength(10);
    expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 1 de 2');

    await usuario.click(paginacao.getByRole('button', { name: 'Próxima' }));
    await waitFor(() => expect(descricoes()).toEqual(['Venda 1']));
    expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 2 de 2');
    expect(api.listagens().at(-1)!.searchParams.get('page')).toBe('1');
    expect(paginacao.getByRole('button', { name: 'Próxima' })).toBeDisabled();

    await usuario.click(paginacao.getByRole('button', { name: 'Anterior' }));
    await waitFor(() => expect(linhas()).toHaveLength(10));
  });

  it('RF-05: exclusão confirmada remove o lançamento e atualiza o resumo', async () => {
    const usuario = iniciar([
      umLancamento({ id: 1, descricao: 'Salário', valor: 1000 }),
      umLancamento({ id: 2, descricao: 'Cinema', valor: 50, tipo: 'SAIDA', categoria: 'LAZER' }),
    ]);
    await esperarLista();

    await usuario.click(screen.getByRole('button', { name: 'Excluir Cinema' }));
    const dialogo = screen.getByRole('dialog', { name: 'Confirmar exclusão' });
    expect(dialogo).toHaveTextContent('Cinema');
    await usuario.click(within(dialogo).getByRole('button', { name: 'Confirmar' }));

    await waitFor(() => expect(descricoes()).toEqual(['Salário']));
    expect(screen.getByTestId('mensagem-sucesso')).toHaveTextContent('Lançamento excluído com sucesso.');
    expect(screen.getByTestId('valor-saldo').textContent).toBe(reais('1.000,00'));
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('RF-05: exclusão cancelada fecha o diálogo e não chama a API', async () => {
    const usuario = iniciar();
    await esperarLista();

    await usuario.click(screen.getByRole('button', { name: 'Excluir Salário' }));
    await usuario.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Cancelar' }));

    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(descricoes()).toEqual(['Salário']);
    expect(api.lancamentos()).toHaveLength(1);
  });

  it('RN-04: exclusão recusada pela API mostra a mensagem recebida', async () => {
    const usuario = iniciar([
      umLancamento({ id: 1, descricao: 'Salário', valor: 100 }),
      umLancamento({ id: 2, descricao: 'Mercado', valor: 60, tipo: 'SAIDA', categoria: 'ALIMENTACAO' }),
    ]);
    await esperarLista();

    await usuario.click(screen.getByRole('button', { name: 'Excluir Salário' }));
    await usuario.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Confirmar' }));

    expect(await screen.findByTestId('mensagem-erro-acao')).toHaveTextContent('A operação deixaria o saldo negativo.');
    expect(descricoes()).toEqual(['Mercado', 'Salário']);
  });

  it('RF-04: editar salva as alterações e atualiza tabela e resumo', async () => {
    const usuario = iniciar([umLancamento({ id: 1, descricao: 'Salário', valor: 1000 })]);
    await esperarLista();

    await usuario.click(screen.getByRole('button', { name: 'Editar Salário' }));
    const dialogo = within(screen.getByRole('dialog', { name: 'Editar lançamento' }));
    const form = within(dialogo.getByRole('form', { name: 'Editar lançamento' }));
    expect(form.getByLabelText('Valor (R$)')).toHaveValue('1000');
    await usuario.clear(form.getByLabelText('Descrição'));
    await usuario.type(form.getByLabelText('Descrição'), 'Salário revisado');
    await usuario.clear(form.getByLabelText('Valor (R$)'));
    await usuario.type(form.getByLabelText('Valor (R$)'), '1500,50');
    await usuario.click(form.getByRole('button', { name: 'Salvar alterações' }));

    await waitFor(() => expect(descricoes()).toEqual(['Salário revisado']));
    expect(screen.getByTestId('mensagem-sucesso')).toHaveTextContent('Lançamento atualizado com sucesso.');
    expect(screen.getByTestId('valor-entradas').textContent).toBe(reais('1.500,50'));
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('RN-05: lançamento com mais de 30 dias aparece com ações desabilitadas', async () => {
    iniciar([umLancamento({ id: 1, descricao: 'Antigo', data: '2026-11-09' })]);
    await esperarLista();

    expect(screen.getByRole('button', { name: 'Editar Antigo' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Excluir Antigo' })).toBeDisabled();
  });

  it('excluir o único item da última página volta para a página anterior', async () => {
    const onze = Array.from({ length: 11 }, (_, i) =>
      umLancamento({ id: i + 1, descricao: `Venda ${i + 1}`, valor: 10, categoria: 'VENDAS', data: '2026-12-05' }),
    );
    const usuario = iniciar(onze);
    await esperarLista();
    await usuario.click(screen.getByRole('button', { name: 'Próxima' }));
    await waitFor(() => expect(descricoes()).toEqual(['Venda 1']));

    await usuario.click(screen.getByRole('button', { name: 'Excluir Venda 1' }));
    await usuario.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Confirmar' }));

    // O texto "Página 1 de 1" aparece antes de a página anterior chegar; espera-se o estado final.
    await waitFor(() => expect(linhas()).toHaveLength(10));
    expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 1 de 1');
    expect(api.listagens().at(-1)!.searchParams.get('page')).toBe('0');
  });
});
