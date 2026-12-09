import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw/http';
import { setupServer } from 'msw/node';
import { afterAll, afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';
import { URL_BASE } from '../api/lancamentosApi';
import type { Lancamento, LancamentoEntrada } from '../api/tipos';
import { agora, entrada, hoje, lancamento } from '../test/dados';
import App from '../App';

const rota = `${URL_BASE}/api/lancamentos`;
let registros: Lancamento[];
let consultasLista: Record<string, string>[];
let consultasResumo: Record<string, string>[];
let exclusoes: number[];

function noPeriodo(item: Lancamento, query: Record<string, string>) {
  return (!query.dataInicio || item.data >= query.dataInicio)
    && (!query.dataFim || item.data <= query.dataFim);
}

const servidor = setupServer(
  http.get(rota, ({ request }) => {
    const query = Object.fromEntries(new URL(request.url).searchParams);
    consultasLista.push(query);
    const pagina = Number(query.page);
    const tamanho = Number(query.size);
    const filtrados = registros.filter((item) => noPeriodo(item, query)
      && (!query.tipo || item.tipo === query.tipo)
      && (!query.categoria || item.categoria === query.categoria));
    return HttpResponse.json({
      conteudo: filtrados.slice(pagina * tamanho, (pagina + 1) * tamanho),
      pagina,
      tamanho,
      totalElementos: filtrados.length,
      totalPaginas: Math.ceil(filtrados.length / tamanho),
    });
  }),
  http.get(`${rota}/resumo`, ({ request }) => {
    const query = Object.fromEntries(new URL(request.url).searchParams);
    consultasResumo.push(query);
    const periodo = registros.filter((item) => noPeriodo(item, query));
    const totalEntradas = periodo.filter((item) => item.tipo === 'ENTRADA').reduce((soma, item) => soma + item.valor, 0);
    const totalSaidas = periodo.filter((item) => item.tipo === 'SAIDA').reduce((soma, item) => soma + item.valor, 0);
    return HttpResponse.json({ totalEntradas, totalSaidas, saldo: totalEntradas - totalSaidas, porCategoria: [] });
  }),
  http.post(rota, async ({ request }) => {
    const dados = await request.json() as LancamentoEntrada;
    const novo = lancamento({ ...dados, id: Math.max(0, ...registros.map(({ id }) => id)) + 1 });
    registros.unshift(novo);
    return HttpResponse.json(novo, { status: 201 });
  }),
  http.put(`${rota}/:id`, async ({ request, params }) => {
    const original = registros.find((item) => item.id === Number(params.id));
    if (!original) return new HttpResponse(null, { status: 404 });

    const dados = await request.json() as LancamentoEntrada;
    const editado = { ...original, ...dados };
    registros = registros.map((item) => item.id === editado.id ? editado : item);
    return HttpResponse.json(editado);
  }),
  http.delete(`${rota}/:id`, ({ params }) => {
    const id = Number(params.id);
    exclusoes.push(id);
    registros = registros.filter((item) => item.id !== id);
    return new HttpResponse(null, { status: 204 });
  }),
);

beforeAll(() => servidor.listen({ onUnhandledFrame: 'error' }));
afterAll(() => servidor.close());
beforeEach(() => {
  vi.setSystemTime(agora);
  registros = [lancamento()];
  consultasLista = [];
  consultasResumo = [];
  exclusoes = [];
});
afterEach(() => {
  servidor.resetHandlers();
  vi.useRealTimers();
});

async function abrirPagina() {
  const user = userEvent.setup();
  render(<App />);
  await screen.findByRole('cell', { name: registros[0].descricao });
  return user;
}

function formularioNovo() {
  return within(screen.getByRole('form', { name: 'Novo lançamento' }));
}

async function cadastrar(user: ReturnType<typeof userEvent.setup>, dados = entrada({ descricao: 'Venda', valor: 50, categoria: 'VENDAS' })) {
  const form = formularioNovo();
  await user.type(form.getByRole('textbox', { name: 'Descrição' }), dados.descricao);
  await user.type(form.getByRole('textbox', { name: 'Valor (R$)' }), String(dados.valor));
  await user.selectOptions(form.getByRole('combobox', { name: 'Tipo' }), dados.tipo);
  await user.selectOptions(form.getByRole('combobox', { name: 'Categoria' }), dados.categoria);
  fireEvent.change(form.getByLabelText('Data'), { target: { value: dados.data } });
  await user.click(form.getByRole('button', { name: 'Registrar lançamento' }));
}

describe('T6 · página integrada à API HTTP', () => {
  it('RF-02 exibe carregamento até receber a lista', async () => {
    let responder!: () => void;
    const pendente = new Promise<void>((resolve) => { responder = resolve; });
    servidor.use(http.get(rota, async () => {
      await pendente;
      return HttpResponse.json({ conteudo: registros, pagina: 0, tamanho: 10, totalElementos: 1, totalPaginas: 1 });
    }));

    render(<App />);
    try {
      expect(screen.getByRole('status')).toHaveTextContent('Carregando…');
    } finally {
      responder();
    }
    expect(await screen.findByRole('cell', { name: 'Salário mensal' })).toBeInTheDocument();
    expect(screen.queryByRole('status')).not.toBeInTheDocument();
  });

  it('RF-02 exibe uma lista vazia quando a API não retorna lançamentos', async () => {
    registros = [];
    render(<App />);
    expect(await screen.findByText('Nenhum lançamento encontrado.')).toBeInTheDocument();
  });

  it('RF-01 e RF-06 cadastra, limpa o formulário e atualiza lista e saldo', async () => {
    const user = await abrirPagina();

    await cadastrar(user);

    expect(await screen.findByRole('cell', { name: 'Venda' })).toBeInTheDocument();
    expect(screen.getByTestId('valor-saldo')).toHaveTextContent('R$ 150,00');
    expect(formularioNovo().getByRole('textbox', { name: 'Descrição' })).toHaveValue('');
    expect(screen.getByText('Lançamento registrado com sucesso.')).toBeInTheDocument();
  });

  it('RF-07 associa os erros HTTP 400 aos campos correspondentes', async () => {
    servidor.use(http.post(rota, () => HttpResponse.json({
      status: 400,
      codigo: 'VALIDACAO',
      mensagem: 'Dados inválidos.',
      erros: [
        { campo: 'descricao', mensagem: 'Descrição rejeitada pelo servidor' },
        { campo: 'valor', mensagem: 'Valor rejeitado pelo servidor' },
      ],
    }, { status: 400 })));
    const user = await abrirPagina();

    await cadastrar(user);

    expect(await screen.findByRole('alert')).toHaveTextContent('Dados inválidos.');
    expect(formularioNovo().getByLabelText('Descrição')).toHaveAccessibleDescription('Descrição rejeitada pelo servidor');
    expect(formularioNovo().getByLabelText('Valor (R$)')).toHaveAccessibleDescription('Valor rejeitado pelo servidor');
  });

  it('RN-04 exibe a mensagem HTTP 422 e mantém lista e saldo', async () => {
    servidor.use(http.post(rota, () => HttpResponse.json({
      status: 422, codigo: 'SALDO_INSUFICIENTE', mensagem: 'Saldo insuficiente para esta saída.',
    }, { status: 422 })));
    const user = await abrirPagina();

    await cadastrar(user, entrada({ descricao: 'Aluguel', valor: 200, tipo: 'SAIDA', categoria: 'MORADIA' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Saldo insuficiente para esta saída.');
    expect(screen.queryByRole('cell', { name: 'Aluguel' })).not.toBeInTheDocument();
    expect(screen.getByTestId('valor-saldo')).toHaveTextContent('R$ 100,00');
  });

  it('RF-07 recupera de uma falha de rede ao tentar novamente', async () => {
    servidor.use(http.get(rota, () => HttpResponse.error(), { once: true }));
    const user = userEvent.setup();
    render(<App />);

    const alerta = await screen.findByRole('alert');
    await user.click(within(alerta).getByRole('button', { name: 'Tentar novamente' }));

    expect(await screen.findByRole('cell', { name: 'Salário mensal' })).toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('RF-02 e RF-06 envia todos os filtros à lista e apenas o período ao resumo', async () => {
    registros.push(lancamento({ id: 2, descricao: 'Almoço', tipo: 'SAIDA', categoria: 'ALIMENTACAO', valor: 20 }));
    const user = await abrirPagina();
    const filtros = within(screen.getByRole('form', { name: 'Filtros' }));

    await user.selectOptions(filtros.getByLabelText('Filtrar por tipo'), 'SAIDA');
    await user.selectOptions(filtros.getByLabelText('Filtrar por categoria'), 'ALIMENTACAO');
    fireEvent.change(filtros.getByLabelText('Data inicial'), { target: { value: hoje } });
    await waitFor(() => expect(screen.queryByRole('status')).not.toBeInTheDocument());
    fireEvent.change(filtros.getByLabelText('Data final'), { target: { value: hoje } });

    await waitFor(() => expect(screen.queryByRole('status')).not.toBeInTheDocument());
    await waitFor(() => {
      expect(consultasLista.at(-1)).toEqual({
        tipo: 'SAIDA', categoria: 'ALIMENTACAO', dataInicio: hoje, dataFim: hoje, page: '0', size: '10',
      });
      expect(consultasResumo.at(-1)).toEqual({ dataInicio: hoje, dataFim: hoje });
      expect(screen.queryByRole('cell', { name: 'Salário mensal' })).not.toBeInTheDocument();
    });
    expect(screen.getByRole('cell', { name: 'Almoço' })).toBeInTheDocument();
    expect(screen.getByTestId('valor-saldo')).toHaveTextContent('R$ 80,00');

    await user.click(filtros.getByRole('button', { name: 'Limpar filtros' }));
    expect(await screen.findByRole('cell', { name: 'Salário mensal' })).toBeInTheDocument();
    expect(consultasLista.at(-1)).toEqual({ page: '0', size: '10' });
    expect(consultasResumo.at(-1)).toEqual({});
  });

  it('RF-02 e RN-07 navega até a segunda página e retorna à primeira', async () => {
    registros = Array.from({ length: 11 }, (_, indice) =>
      lancamento({ id: 11 - indice, descricao: `Registro ${11 - indice}` }));
    const user = await abrirPagina();

    await user.click(screen.getByRole('button', { name: 'Próxima' }));

    expect(await screen.findByRole('cell', { name: 'Registro 1' })).toBeInTheDocument();
    expect(consultasLista.at(-1)).toEqual({ page: '1', size: '10' });
    expect(screen.getByText('Página 2 de 2')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Próxima' })).toBeDisabled();

    await user.click(screen.getByRole('button', { name: 'Anterior' }));
    expect(await screen.findByRole('cell', { name: 'Registro 11' })).toBeInTheDocument();
  });

  it('RF-04 edita um lançamento e atualiza o saldo', async () => {
    const user = await abrirPagina();
    await user.click(screen.getByRole('button', { name: 'Editar Salário mensal' }));
    const dialogo = within(screen.getByRole('dialog', { name: 'Editar lançamento' }));
    const valor = dialogo.getByRole('textbox', { name: 'Valor (R$)' });
    expect(valor).toHaveValue('100');

    await user.clear(valor);
    await user.type(valor, '175');
    await user.click(dialogo.getByRole('button', { name: 'Salvar alterações' }));

    expect(await screen.findByRole('cell', { name: /^R\$\s175,00$/ })).toBeInTheDocument();
    expect(screen.getByTestId('valor-saldo')).toHaveTextContent('R$ 175,00');
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('RF-05 exclui somente após a confirmação', async () => {
    const user = await abrirPagina();
    await user.click(screen.getByRole('button', { name: 'Excluir Salário mensal' }));
    const dialogo = within(screen.getByRole('dialog', { name: 'Confirmar exclusão' }));
    expect(exclusoes).toEqual([]);

    await user.click(dialogo.getByRole('button', { name: 'Confirmar' }));

    expect(await screen.findByText('Nenhum lançamento encontrado.')).toBeInTheDocument();
    expect(exclusoes).toEqual([1]);
    expect(screen.getByTestId('valor-saldo')).toHaveTextContent('R$ 0,00');
  });

  it('RF-05 cancela a exclusão sem enviar DELETE', async () => {
    const user = await abrirPagina();
    await user.click(screen.getByRole('button', { name: 'Excluir Salário mensal' }));

    await user.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Cancelar' }));

    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(screen.getByRole('cell', { name: 'Salário mensal' })).toBeInTheDocument();
    expect(exclusoes).toEqual([]);
  });
});
