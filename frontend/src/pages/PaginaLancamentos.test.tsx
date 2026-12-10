import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { afterAll, afterEach, beforeAll, beforeEach, describe, expect, it } from 'vitest';
import { umLancamento } from '../test/fabricas';
import { iniciarDados, servidor, urlsListagem, urlsResumo } from '../test/servidorFalso';
import { hojeIso } from '../utils/datas';
import PaginaLancamentos from './PaginaLancamentos';

type Usuario = ReturnType<typeof userEvent.setup>;

// onUnhandledFrame: 'error' (nome da opção no MSW 3; antes era onUnhandledRequest) faz qualquer requisição não prevista derrubar o teste.
beforeAll(() => servidor.listen({ onUnhandledFrame: 'error' }));
beforeEach(() => iniciarDados());
afterEach(() => servidor.resetHandlers());
afterAll(() => servidor.close());

/** Preenche e envia o formulário "Novo lançamento" (o de edição tem os mesmos rótulos). */
async function registrar(
  user: Usuario,
  dados: { descricao: string; valor: string; tipo: 'ENTRADA' | 'SAIDA'; categoria: string; data?: string },
) {
  const form = within(screen.getByRole('form', { name: 'Novo lançamento' }));
  await user.type(form.getByLabelText('Descrição'), dados.descricao);
  await user.type(form.getByLabelText('Valor (R$)'), dados.valor);
  await user.selectOptions(form.getByLabelText('Tipo'), dados.tipo);
  await user.selectOptions(form.getByLabelText('Categoria'), dados.categoria);
  await user.type(form.getByLabelText('Data'), dados.data ?? hojeIso());
  await user.click(form.getByRole('button', { name: 'Registrar lançamento' }));
}

async function aguardarLista() {
  await waitFor(() => expect(screen.queryByRole('status')).not.toBeInTheDocument());
}

function lancamentosNumerados(quantidade: number) {
  return Array.from({ length: quantidade }, (_, i) =>
    umLancamento({ id: i + 1, descricao: `Item ${i + 1}`, valor: 10, data: hojeIso() }),
  );
}

describe('RF-07: página de lançamentos', () => {
  it('mostra "Carregando…" e depois a lista', async () => {
    iniciarDados([umLancamento({ descricao: 'Pagamento de dezembro', data: hojeIso() })]);
    render(<PaginaLancamentos />);

    expect(screen.getByRole('status')).toHaveTextContent('Carregando');
    expect(await screen.findByText('Pagamento de dezembro')).toBeInTheDocument();
    expect(screen.queryByRole('status')).not.toBeInTheDocument();
  });

  it('RF-01 / RF-06: registrar com sucesso adiciona a linha, atualiza o resumo e limpa o formulário', async () => {
    const user = userEvent.setup();
    render(<PaginaLancamentos />);
    await aguardarLista();
    expect(screen.queryAllByTestId('linha-lancamento')).toHaveLength(0);

    await registrar(user, { descricao: 'Pagamento de dezembro', valor: '1000,00', tipo: 'ENTRADA', categoria: 'SALARIO' });

    expect(await screen.findByTestId('mensagem-sucesso')).toHaveTextContent('Lançamento registrado com sucesso.');
    await waitFor(() => expect(screen.getAllByTestId('linha-lancamento')).toHaveLength(1));
    expect(screen.getByTestId('valor-entradas')).toHaveTextContent(/^R\$\s1\.000,00$/);
    expect(screen.getByTestId('valor-saldo')).toHaveTextContent(/^R\$\s1\.000,00$/);
    const form = within(screen.getByRole('form', { name: 'Novo lançamento' }));
    expect(form.getByLabelText('Descrição')).toHaveValue('');
    expect(form.getByLabelText('Valor (R$)')).toHaveValue('');
  });

  it('RN-01: erro 400 da API aparece junto ao campo indicado', async () => {
    servidor.use(
      http.post('*/api/lancamentos', () =>
        HttpResponse.json(
          {
            status: 400,
            codigo: 'VALIDACAO',
            mensagem: 'Dados inválidos.',
            erros: [{ campo: 'descricao', mensagem: 'já existe um lançamento igual' }],
          },
          { status: 400 },
        ),
      ),
    );
    const user = userEvent.setup();
    render(<PaginaLancamentos />);
    await aguardarLista();

    await registrar(user, { descricao: 'Mercado', valor: '10,00', tipo: 'ENTRADA', categoria: 'OUTROS' });

    expect(await screen.findByTestId('erro-descricao')).toHaveTextContent('já existe um lançamento igual');
    expect(screen.getByTestId('erro-formulario')).toHaveTextContent('Dados inválidos.');
  });

  it('RN-04: mostra a mensagem de saldo insuficiente devolvida pela API', async () => {
    servidor.use(
      http.post('*/api/lancamentos', () =>
        HttpResponse.json(
          { status: 422, codigo: 'SALDO_INSUFICIENTE', mensagem: 'A operação deixaria o saldo negativo.', erros: [] },
          { status: 422 },
        ),
      ),
    );
    const user = userEvent.setup();
    render(<PaginaLancamentos />);
    await aguardarLista();

    await registrar(user, { descricao: 'Mercado', valor: '10,00', tipo: 'SAIDA', categoria: 'ALIMENTACAO' });

    expect(await screen.findByTestId('erro-formulario')).toHaveTextContent('A operação deixaria o saldo negativo.');
    expect(screen.queryAllByTestId('linha-lancamento')).toHaveLength(0);
  });

  it('falha de rede mostra alerta com "Tentar novamente" e a lista aparece depois de tentar de novo', async () => {
    iniciarDados([umLancamento({ descricao: 'Pagamento de dezembro', data: hojeIso() })]);
    servidor.use(http.get('*/api/lancamentos', () => HttpResponse.error()));
    const user = userEvent.setup();
    render(<PaginaLancamentos />);

    const alerta = await screen.findByRole('alert');
    expect(alerta).toHaveTextContent('Não foi possível carregar os lançamentos.');
    expect(screen.queryByText('Pagamento de dezembro')).not.toBeInTheDocument();

    servidor.resetHandlers();
    await user.click(within(alerta).getByRole('button', { name: 'Tentar novamente' }));

    expect(await screen.findByText('Pagamento de dezembro')).toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('RF-02: filtrar por tipo envia tipo=SAIDA na requisição', async () => {
    iniciarDados([
      umLancamento({ descricao: 'Pagamento de dezembro', tipo: 'ENTRADA', data: hojeIso() }),
      umLancamento({ descricao: 'Mercado', tipo: 'SAIDA', categoria: 'ALIMENTACAO', valor: 50, data: hojeIso() }),
    ]);
    const user = userEvent.setup();
    render(<PaginaLancamentos />);
    await screen.findByText('Pagamento de dezembro');

    await user.selectOptions(screen.getByLabelText('Filtrar por tipo'), 'SAIDA');

    await waitFor(() => expect(urlsListagem.at(-1)?.searchParams.get('tipo')).toBe('SAIDA'));
    await waitFor(() => expect(screen.queryByText('Pagamento de dezembro')).not.toBeInTheDocument());
    expect(screen.getByText('Mercado')).toBeInTheDocument();
  });

  it('RF-02 / RF-06: o período vai para a listagem e para o resumo, mas o tipo só vai para a listagem', async () => {
    iniciarDados([umLancamento({ descricao: 'Pagamento de dezembro', data: hojeIso() })]);
    const user = userEvent.setup();
    render(<PaginaLancamentos />);
    await screen.findByText('Pagamento de dezembro');

    await user.selectOptions(screen.getByLabelText('Filtrar por tipo'), 'SAIDA');
    fireEvent.change(screen.getByLabelText('Data inicial'), { target: { value: '2026-12-01' } });
    fireEvent.change(screen.getByLabelText('Data final'), { target: { value: '2026-12-31' } });

    // As requisições de uma mesma interação podem chegar ao servidor fora de ordem; por isso
    // procuramos a que tem o período completo, em vez de olhar só a última (.at(-1)).
    const comPeriodoCompleto = (url: URL) =>
      url.searchParams.get('dataInicio') === '2026-12-01' && url.searchParams.get('dataFim') === '2026-12-31';
    await waitFor(() => expect(urlsListagem.some(comPeriodoCompleto)).toBe(true));
    await waitFor(() => expect(urlsResumo.some(comPeriodoCompleto)).toBe(true));

    expect(urlsListagem.find(comPeriodoCompleto)!.searchParams.get('tipo')).toBe('SAIDA');
    expect(urlsResumo.find(comPeriodoCompleto)!.searchParams.has('tipo')).toBe(false);
    // nenhuma requisição de resumo, em nenhum momento, levou o tipo
    expect(urlsResumo.every((url) => !url.searchParams.has('tipo'))).toBe(true);
  });

  it('"Limpar filtros" volta a pedir a lista sem filtros', async () => {
    iniciarDados([umLancamento({ descricao: 'Pagamento de dezembro', data: hojeIso() })]);
    const user = userEvent.setup();
    render(<PaginaLancamentos />);
    await screen.findByText('Pagamento de dezembro');
    await user.selectOptions(screen.getByLabelText('Filtrar por tipo'), 'SAIDA');
    await waitFor(() => expect(urlsListagem.at(-1)?.searchParams.get('tipo')).toBe('SAIDA'));

    await user.click(screen.getByRole('button', { name: 'Limpar filtros' }));

    await waitFor(() => expect(urlsListagem.at(-1)?.searchParams.has('tipo')).toBe(false));
    expect(screen.getByLabelText('Filtrar por tipo')).toHaveValue('');
    expect(await screen.findByText('Pagamento de dezembro')).toBeInTheDocument();
  });

  it('RN-07: com 11 lançamentos há 2 páginas e "Próxima" pede page=1', async () => {
    iniciarDados(lancamentosNumerados(11));
    const user = userEvent.setup();
    render(<PaginaLancamentos />);

    await screen.findByText('Item 11');
    expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 1 de 2');
    expect(screen.getAllByTestId('linha-lancamento')).toHaveLength(10);

    await user.click(screen.getByRole('button', { name: 'Próxima' }));

    await waitFor(() => expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 2 de 2'));
    expect(urlsListagem.at(-1)?.searchParams.get('page')).toBe('1');
    expect(await screen.findByText('Item 1')).toBeInTheDocument();
    expect(screen.getAllByTestId('linha-lancamento')).toHaveLength(1);
  });

  it('RF-05: excluir com confirmação remove a linha e mostra a mensagem de sucesso', async () => {
    iniciarDados([umLancamento({ descricao: 'Mercado', tipo: 'SAIDA', categoria: 'ALIMENTACAO', data: hojeIso() })]);
    const user = userEvent.setup();
    render(<PaginaLancamentos />);
    await screen.findByText('Mercado');

    await user.click(screen.getByRole('button', { name: 'Excluir Mercado' }));
    const dialogo = await screen.findByRole('dialog', { name: 'Confirmar exclusão' });
    await user.click(within(dialogo).getByRole('button', { name: 'Confirmar' }));

    expect(await screen.findByTestId('mensagem-sucesso')).toHaveTextContent('Lançamento excluído com sucesso.');
    await waitFor(() => expect(screen.queryByText('Mercado')).not.toBeInTheDocument());
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(await screen.findByText('Nenhum lançamento encontrado.')).toBeInTheDocument();
  });

  it('RF-05: cancelar a exclusão fecha o diálogo e mantém a linha', async () => {
    iniciarDados([umLancamento({ descricao: 'Mercado', tipo: 'SAIDA', categoria: 'ALIMENTACAO', data: hojeIso() })]);
    const user = userEvent.setup();
    render(<PaginaLancamentos />);
    await screen.findByText('Mercado');

    await user.click(screen.getByRole('button', { name: 'Excluir Mercado' }));
    const dialogo = await screen.findByRole('dialog', { name: 'Confirmar exclusão' });
    await user.click(within(dialogo).getByRole('button', { name: 'Cancelar' }));

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(screen.getByText('Mercado')).toBeInTheDocument();
    expect(screen.queryByTestId('mensagem-sucesso')).not.toBeInTheDocument();
  });

  it('RN-05: exclusão recusada pela API (422) mostra a mensagem recebida', async () => {
    iniciarDados([umLancamento({ descricao: 'Mercado', tipo: 'SAIDA', categoria: 'ALIMENTACAO', data: hojeIso() })]);
    servidor.use(
      http.delete('*/api/lancamentos/:id', () =>
        HttpResponse.json(
          { status: 422, codigo: 'LANCAMENTO_FECHADO', mensagem: 'O lançamento tem mais de 30 dias.', erros: [] },
          { status: 422 },
        ),
      ),
    );
    const user = userEvent.setup();
    render(<PaginaLancamentos />);
    await screen.findByText('Mercado');

    await user.click(screen.getByRole('button', { name: 'Excluir Mercado' }));
    const dialogo = await screen.findByRole('dialog', { name: 'Confirmar exclusão' });
    await user.click(within(dialogo).getByRole('button', { name: 'Confirmar' }));

    expect(await screen.findByTestId('mensagem-erro-acao')).toHaveTextContent('O lançamento tem mais de 30 dias.');
    expect(screen.getByText('Mercado')).toBeInTheDocument();
    expect(screen.queryByTestId('mensagem-sucesso')).not.toBeInTheDocument();
  });

  it('com a base vazia mostra "Nenhum lançamento encontrado."', async () => {
    render(<PaginaLancamentos />);

    expect(await screen.findByText('Nenhum lançamento encontrado.')).toBeInTheDocument();
    expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 1 de 1');
  });

  it('RF-04: editar abre o diálogo preenchido e a tabela mostra os novos valores', async () => {
    iniciarDados([umLancamento({ descricao: 'Mercado', tipo: 'SAIDA', categoria: 'ALIMENTACAO', valor: 50, data: hojeIso() })]);
    const user = userEvent.setup();
    render(<PaginaLancamentos />);
    await screen.findByText('Mercado');

    await user.click(screen.getByRole('button', { name: 'Editar Mercado' }));
    const dialogo = await screen.findByRole('dialog', { name: 'Editar lançamento' });
    const form = within(within(dialogo).getByRole('form', { name: 'Editar lançamento' }));
    expect(form.getByLabelText('Descrição')).toHaveValue('Mercado');
    expect(form.getByLabelText('Valor (R$)')).toHaveValue('50');

    await user.clear(form.getByLabelText('Descrição'));
    await user.type(form.getByLabelText('Descrição'), 'Supermercado');
    await user.click(form.getByRole('button', { name: 'Salvar alterações' }));

    expect(await screen.findByTestId('mensagem-sucesso')).toHaveTextContent('Lançamento atualizado com sucesso.');
    expect(await screen.findByText('Supermercado')).toBeInTheDocument();
    expect(screen.queryByText('Mercado')).not.toBeInTheDocument();
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('RF-02: ao excluir o único item da última página, a tela volta para a página anterior', async () => {
    iniciarDados(lancamentosNumerados(11));
    const user = userEvent.setup();
    render(<PaginaLancamentos />);
    await screen.findByText('Item 11');
    await user.click(screen.getByRole('button', { name: 'Próxima' }));
    await screen.findByText('Item 1');

    await user.click(screen.getByRole('button', { name: 'Excluir Item 1' }));
    const dialogo = await screen.findByRole('dialog', { name: 'Confirmar exclusão' });
    await user.click(within(dialogo).getByRole('button', { name: 'Confirmar' }));

    await waitFor(() => expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 1 de 1'));
    expect(await screen.findByText('Item 11')).toBeInTheDocument();
    expect(screen.getAllByTestId('linha-lancamento')).toHaveLength(10);
  });
});
