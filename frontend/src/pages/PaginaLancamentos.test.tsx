import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import App from '../App';
import { AGORA, HOJE, semNbsp, umLancamento, umaSaida } from '../test/fabricas';
import { banco, consultasFeitas, reiniciarBanco, servidor, URL_API } from '../test/servidorApi';

// T6 – página completa + camada HTTP real (fetch), com a API simulada pelo MSW.

beforeAll(() => servidor.listen({ onUnhandledFrame: 'error' }));
afterEach(() => servidor.resetHandlers());
afterAll(() => servidor.close());

beforeEach(() => {
  vi.useFakeTimers({ toFake: ['Date'] });
  vi.setSystemTime(AGORA);
  reiniciarBanco();
});
afterEach(() => {
  vi.useRealTimers();
});

const saldoNaTela = () => semNbsp(screen.getByTestId('valor-saldo').textContent);
const linhas = () => screen.queryAllByTestId('linha-lancamento');

async function abrirPagina() {
  const user = userEvent.setup();
  render(<App />);
  await waitFor(() => expect(screen.queryByRole('status')).not.toBeInTheDocument());
  return user;
}

async function registrar(
  user: ReturnType<typeof userEvent.setup>,
  { descricao, valor, tipo }: { descricao: string; valor: string; tipo: 'Entrada' | 'Saída' },
) {
  const form = screen.getByRole('form', { name: 'Novo lançamento' });
  await user.type(within(form).getByLabelText('Descrição'), descricao);
  await user.type(within(form).getByLabelText('Valor (R$)'), valor);
  await user.selectOptions(within(form).getByLabelText('Tipo'), tipo);
  await user.selectOptions(within(form).getByLabelText('Categoria'), 'Outros');
  await user.type(within(form).getByLabelText('Data'), HOJE);
  await user.click(within(form).getByRole('button', { name: 'Registrar lançamento' }));
}

describe('PaginaLancamentos (integração com MSW)', () => {
  it('RF-02/RF-06: mostra "Carregando…" e depois a lista e o resumo', async () => {
    reiniciarBanco([umLancamento({ id: 1, valor: 3500 }), umaSaida({ id: 2, valor: 1200.5 })]);

    render(<App />);

    expect(screen.getByRole('status')).toHaveTextContent('Carregando…');
    await waitFor(() => expect(linhas()).toHaveLength(2));
    expect(screen.queryByRole('status')).not.toBeInTheDocument();
    expect(saldoNaTela()).toBe('R$ 2.299,50');
  });

  it('mostra "Nenhum lançamento encontrado." quando não há dados', async () => {
    await abrirPagina();

    expect(screen.getByText('Nenhum lançamento encontrado.')).toBeInTheDocument();
    expect(saldoNaTela()).toBe('R$ 0,00');
  });

  it('RF-01: criação com sucesso atualiza lista e resumo e limpa o formulário', async () => {
    const user = await abrirPagina();

    await registrar(user, { descricao: 'Venda de bolo', valor: '80,50', tipo: 'Entrada' });

    expect(await screen.findByTestId('mensagem-sucesso')).toHaveTextContent('Lançamento registrado com sucesso.');
    await waitFor(() => expect(linhas()).toHaveLength(1));
    expect(within(linhas()[0]).getByText('Venda de bolo')).toBeInTheDocument();
    expect(saldoNaTela()).toBe('R$ 80,50');
    expect(screen.getByLabelText('Descrição')).toHaveValue('');
    expect(banco.lancamentos).toHaveLength(1);
  });

  it('erro 400 da API mostra a mensagem junto ao campo', async () => {
    servidor.use(
      http.post(URL_API, () =>
        HttpResponse.json(
          {
            status: 400,
            codigo: 'VALIDACAO',
            mensagem: 'Dados inválidos.',
            erros: [{ campo: 'data', mensagem: 'não pode ser futura' }],
          },
          { status: 400 },
        ),
      ),
    );
    const user = await abrirPagina();

    await registrar(user, { descricao: 'Mercado', valor: '10', tipo: 'Entrada' });

    expect(await screen.findByTestId('erro-data')).toHaveTextContent('não pode ser futura');
    expect(screen.getByTestId('erro-formulario')).toHaveTextContent('Dados inválidos.');
  });

  it('RN-04: erro 422 SALDO_INSUFICIENTE é exibido e a lista não muda', async () => {
    reiniciarBanco([umLancamento({ id: 1, valor: 100 })]);
    const user = await abrirPagina();

    await registrar(user, { descricao: 'Viagem', valor: '150', tipo: 'Saída' });

    expect(await screen.findByTestId('erro-formulario')).toHaveTextContent('A operação deixaria o saldo negativo.');
    expect(linhas()).toHaveLength(1);
    expect(saldoNaTela()).toBe('R$ 100,00');
  });

  it('falha de rede mostra alerta e "Tentar novamente" recarrega', async () => {
    reiniciarBanco([umLancamento({ id: 1 })]);
    servidor.use(http.get(URL_API, () => HttpResponse.error(), { once: true }));
    const user = userEvent.setup();
    render(<App />);

    const alerta = await screen.findByRole('alert');
    expect(alerta).toHaveTextContent('Não foi possível carregar os lançamentos.');

    await user.click(within(alerta).getByRole('button', { name: 'Tentar novamente' }));

    await waitFor(() => expect(linhas()).toHaveLength(1));
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('filtros enviam os parâmetros corretos; o resumo recebe só o período', async () => {
    reiniciarBanco([
      umLancamento({ id: 1, data: '2026-12-01' }),
      umaSaida({ id: 2, valor: 10, data: '2026-12-05' }),
      umaSaida({ id: 3, valor: 20, data: '2026-11-20' }),
    ]);
    const user = await abrirPagina();

    await user.selectOptions(screen.getByLabelText('Filtrar por tipo'), 'Saída');
    await user.type(screen.getByLabelText('Data inicial'), '2026-12-01');
    await user.type(screen.getByLabelText('Data final'), '2026-12-10');

    await waitFor(() => expect(consultasFeitas('').at(-1)?.searchParams.get('dataFim')).toBe('2026-12-10'));
    await waitFor(() => expect(saldoNaTela()).toBe('R$ 3.490,00'));
    expect(linhas()).toHaveLength(1);
    const lista = consultasFeitas('').at(-1)!.searchParams;
    expect(lista.get('tipo')).toBe('SAIDA');
    expect(lista.get('dataInicio')).toBe('2026-12-01');
    expect(lista.get('dataFim')).toBe('2026-12-10');
    expect(lista.get('page')).toBe('0');
    const resumo = consultasFeitas('/resumo').at(-1)!.searchParams;
    expect(resumo.get('tipo')).toBeNull();
    expect(resumo.get('dataInicio')).toBe('2026-12-01');

    await user.click(screen.getByRole('button', { name: 'Limpar filtros' }));

    await waitFor(() => expect(linhas()).toHaveLength(3));
    expect([...consultasFeitas('').at(-1)!.searchParams.keys()]).toEqual(['page', 'size']);
  });

  it('RN-07: paginação com Anterior/Próxima e "Página X de Y"', async () => {
    reiniciarBanco(
      Array.from({ length: 12 }, (_, i) =>
        umLancamento({ id: i + 1, descricao: `Lançamento ${i + 1}`, valor: 10 }),
      ),
    );
    const user = await abrirPagina();

    expect(linhas()).toHaveLength(10);
    expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 1 de 2');

    await user.click(screen.getByRole('button', { name: 'Próxima' }));

    await waitFor(() => expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 2 de 2'));
    expect(linhas()).toHaveLength(2);
    expect(consultasFeitas('').at(-1)!.searchParams.get('page')).toBe('1');

    await user.click(screen.getByRole('button', { name: 'Anterior' }));
    await waitFor(() => expect(linhas()).toHaveLength(10));
  });

  it('RF-05: exclusão confirmada remove o lançamento e atualiza o resumo', async () => {
    reiniciarBanco([umLancamento({ id: 1, valor: 100 }), umaSaida({ id: 2, descricao: 'Cinema', valor: 30 })]);
    const user = await abrirPagina();

    await user.click(screen.getByRole('button', { name: 'Excluir Cinema' }));
    const dialogo = screen.getByRole('dialog', { name: 'Confirmar exclusão' });
    await user.click(within(dialogo).getByRole('button', { name: 'Confirmar' }));

    expect(await screen.findByTestId('mensagem-sucesso')).toHaveTextContent('Lançamento excluído com sucesso.');
    await waitFor(() => expect(linhas()).toHaveLength(1));
    expect(saldoNaTela()).toBe('R$ 100,00');
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('RF-05: exclusão cancelada não chama a API', async () => {
    reiniciarBanco([umLancamento({ id: 1, descricao: 'Salário' })]);
    const user = await abrirPagina();

    await user.click(screen.getByRole('button', { name: 'Excluir Salário' }));
    await user.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Cancelar' }));

    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(linhas()).toHaveLength(1);
    expect(banco.requisicoes.some((r) => r.method === 'DELETE')).toBe(false);
  });

  it('RN-04: exclusão recusada pela API mostra a mensagem recebida', async () => {
    reiniciarBanco([umLancamento({ id: 1, descricao: 'Salário', valor: 100 }), umaSaida({ id: 2, valor: 60 })]);
    const user = await abrirPagina();

    await user.click(screen.getByRole('button', { name: 'Excluir Salário' }));
    await user.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Confirmar' }));

    expect(await screen.findByTestId('mensagem-erro-acao')).toHaveTextContent('A operação deixaria o saldo negativo.');
    await waitFor(() => expect(linhas()).toHaveLength(2));
  });

  it('RF-04: edição pelo diálogo atualiza tabela e resumo', async () => {
    reiniciarBanco([umLancamento({ id: 1, descricao: 'Freela', valor: 100 })]);
    const user = await abrirPagina();

    await user.click(screen.getByRole('button', { name: 'Editar Freela' }));
    const form = screen.getByRole('form', { name: 'Editar lançamento' });
    expect(within(form).getByLabelText('Descrição')).toHaveValue('Freela');
    await user.clear(within(form).getByLabelText('Valor (R$)'));
    await user.type(within(form).getByLabelText('Valor (R$)'), '250');
    await user.click(within(form).getByRole('button', { name: 'Salvar alterações' }));

    expect(await screen.findByTestId('mensagem-sucesso')).toHaveTextContent('Lançamento atualizado com sucesso.');
    await waitFor(() => expect(saldoNaTela()).toBe('R$ 250,00'));
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });
});
