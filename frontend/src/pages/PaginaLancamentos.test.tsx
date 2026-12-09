import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { afterAll, afterEach, beforeAll, beforeEach, describe, expect, it } from 'vitest';
import type { Lancamento } from '../api/tipos';
import { diasAtras, normalizarEspacos, umLancamento } from '../test/builders';
import { estadoApi, requisicoes, resetarEstado, type RegistroRequisicao } from '../test/handlers';
import { server } from '../test/mswServer';
import PaginaLancamentos from './PaginaLancamentos';

beforeAll(() => server.listen({ onUnhandledFrame: 'error' }));
beforeEach(() => resetarEstado());
afterEach(() => server.resetHandlers());
afterAll(() => server.close());

const SEMENTE: Lancamento[] = [
  umLancamento({ id: 1, descricao: 'Salário', valor: 1000, tipo: 'ENTRADA', categoria: 'SALARIO', data: diasAtras(2) }),
  umLancamento({ id: 2, descricao: 'Mercado', valor: 250, tipo: 'SAIDA', categoria: 'ALIMENTACAO', data: diasAtras(1) }),
];

/** Cria N lançamentos com datas distintas (todos dentro da janela de 30 dias). */
function massa(quantidade: number): Lancamento[] {
  return Array.from({ length: quantidade }, (_, i) =>
    umLancamento({ id: i + 1, descricao: 'Item ' + (i + 1), valor: 10, data: diasAtras(i) }),
  );
}

function abrir(lista: Lancamento[] = SEMENTE) {
  resetarEstado(lista);
  render(<PaginaLancamentos />);
}

function ultima(lista: RegistroRequisicao[]): RegistroRequisicao | undefined {
  return lista[lista.length - 1];
}

function valorDoCartao(id: string): string {
  return normalizarEspacos(screen.getByTestId(id).textContent);
}

async function aguardarLinhas(quantidade: number) {
  await waitFor(() => expect(screen.getAllByTestId('linha-lancamento')).toHaveLength(quantidade));
}

async function registrar(
  usuario: ReturnType<typeof userEvent.setup>,
  campos: { descricao: string; valor: string; tipo: string; categoria: string },
) {
  const formulario = screen.getByRole('form', { name: 'Novo lançamento' });
  await usuario.type(within(formulario).getByLabelText('Descrição'), campos.descricao);
  await usuario.type(within(formulario).getByLabelText('Valor (R$)'), campos.valor);
  await usuario.selectOptions(within(formulario).getByLabelText('Tipo'), campos.tipo);
  await usuario.selectOptions(within(formulario).getByLabelText('Categoria'), campos.categoria);
  fireEvent.change(within(formulario).getByLabelText('Data'), { target: { value: diasAtras(0) } });
  await usuario.click(within(formulario).getByRole('button', { name: 'Registrar lançamento' }));
}

describe('PaginaLancamentos (integração com MSW)', () => {
  it('mostra o estado de carregamento e depois a lista e os cartões de resumo', async () => {
    abrir();

    expect(screen.getByRole('status')).toHaveTextContent('Carregando');

    await aguardarLinhas(2);
    await waitFor(() => expect(screen.queryByRole('status')).not.toBeInTheDocument());
    expect(valorDoCartao('valor-entradas')).toBe('R$ 1.000,00');
    expect(valorDoCartao('valor-saidas')).toBe('R$ 250,00');
    expect(valorDoCartao('valor-saldo')).toBe('R$ 750,00');
  });

  it('exibe "Nenhum lançamento encontrado." quando a lista está vazia', async () => {
    abrir([]);

    expect(await screen.findByText('Nenhum lançamento encontrado.')).toBeInTheDocument();
    expect(valorDoCartao('valor-saldo')).toBe('R$ 0,00');
  });

  it('cria um lançamento: atualiza tabela e resumo, mostra sucesso e limpa o formulário', async () => {
    abrir();
    await aguardarLinhas(2);
    const usuario = userEvent.setup();

    await registrar(usuario, { descricao: 'Venda de bolo', valor: '100', tipo: 'ENTRADA', categoria: 'VENDAS' });

    expect(await screen.findByTestId('mensagem-sucesso')).toHaveTextContent('Lançamento registrado com sucesso.');
    await aguardarLinhas(3);
    expect(screen.getByText('Venda de bolo')).toBeInTheDocument();
    await waitFor(() => expect(valorDoCartao('valor-saldo')).toBe('R$ 850,00'));
    const formulario = screen.getByRole('form', { name: 'Novo lançamento' });
    expect(within(formulario).getByLabelText('Descrição')).toHaveValue('');
    expect(ultima(requisicoes('POST', '/api/lancamentos'))?.corpo).toMatchObject({
      descricao: 'Venda de bolo',
      valor: 100,
      tipo: 'ENTRADA',
      categoria: 'VENDAS',
    });
  });

  it('mostra junto aos campos os erros 400 VALIDACAO devolvidos pela API', async () => {
    abrir();
    await aguardarLinhas(2);
    server.use(
      http.post('*/api/lancamentos', () =>
        HttpResponse.json(
          {
            codigo: 'VALIDACAO',
            mensagem: 'Dados inválidos.',
            erros: [{ campo: 'descricao', mensagem: 'tamanho inválido no servidor' }],
          },
          { status: 400 },
        ),
      ),
    );

    await registrar(userEvent.setup(), { descricao: 'Venda de bolo', valor: '100', tipo: 'ENTRADA', categoria: 'VENDAS' });

    const formulario = screen.getByRole('form', { name: 'Novo lançamento' });
    expect(await within(formulario).findByTestId('erro-descricao')).toHaveTextContent('tamanho inválido no servidor');
    expect(within(formulario).getByTestId('erro-formulario')).toHaveTextContent('Dados inválidos.');
  });

  it('exibe o 422 SALDO_INSUFICIENTE no alerta do formulário sem alterar a lista', async () => {
    abrir();
    await aguardarLinhas(2);
    server.use(
      http.post('*/api/lancamentos', () =>
        HttpResponse.json(
          { codigo: 'SALDO_INSUFICIENTE', mensagem: 'Saldo insuficiente para esta saída.' },
          { status: 422 },
        ),
      ),
    );

    await registrar(userEvent.setup(), { descricao: 'Compra grande', valor: '5000', tipo: 'SAIDA', categoria: 'LAZER' });

    const formulario = screen.getByRole('form', { name: 'Novo lançamento' });
    expect(await within(formulario).findByTestId('erro-formulario')).toHaveTextContent(
      'Saldo insuficiente para esta saída.',
    );
    expect(screen.getAllByTestId('linha-lancamento')).toHaveLength(2);
    expect(valorDoCartao('valor-saldo')).toBe('R$ 750,00');
  });

  it('mostra alerta em falha de rede e se recupera com "Tentar novamente"', async () => {
    resetarEstado(SEMENTE);
    server.use(http.get('*/api/lancamentos', () => HttpResponse.error()));
    render(<PaginaLancamentos />);

    expect(await screen.findByRole('alert')).toHaveTextContent('Não foi possível carregar os lançamentos.');

    server.resetHandlers();
    await userEvent.setup().click(screen.getByRole('button', { name: 'Tentar novamente' }));

    await aguardarLinhas(2);
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('aplica filtros nas requisições (resumo só com o período) e os remove em "Limpar filtros"', async () => {
    abrir();
    await aguardarLinhas(2);
    const usuario = userEvent.setup();
    const filtros = screen.getByRole('form', { name: 'Filtros' });
    const inicio = diasAtras(5);
    const fim = diasAtras(0);

    await usuario.selectOptions(within(filtros).getByLabelText('Filtrar por tipo'), 'SAIDA');
    await usuario.selectOptions(within(filtros).getByLabelText('Filtrar por categoria'), 'ALIMENTACAO');
    fireEvent.change(within(filtros).getByLabelText('Data inicial'), { target: { value: inicio } });
    fireEvent.change(within(filtros).getByLabelText('Data final'), { target: { value: fim } });

    // As respostas podem chegar fora de ordem: procura a requisição com todos os filtros aplicados.
    await waitFor(() => {
      const completa = requisicoes('GET', '/api/lancamentos').find((r) => r.url.searchParams.get('dataFim') === fim);
      expect(completa?.url.searchParams.get('tipo')).toBe('SAIDA');
      expect(completa?.url.searchParams.get('categoria')).toBe('ALIMENTACAO');
      expect(completa?.url.searchParams.get('dataInicio')).toBe(inicio);
    });
    await waitFor(() => {
      const resumo = requisicoes('GET', '/resumo').find((r) => r.url.searchParams.get('dataFim') === fim)?.url
        .searchParams;
      expect(resumo?.get('dataInicio')).toBe(inicio);
      expect(resumo?.has('tipo')).toBe(false);
      expect(resumo?.has('categoria')).toBe(false);
    });
    await aguardarLinhas(1);
    expect(screen.getByText('Mercado')).toBeInTheDocument();

    const antes = estadoApi.requisicoes.length;
    await usuario.click(within(filtros).getByRole('button', { name: 'Limpar filtros' }));

    await waitFor(() => {
      const sem = requisicoes('GET', '/api/lancamentos')
        .filter((r) => estadoApi.requisicoes.indexOf(r) >= antes)
        .find((r) => !r.url.searchParams.has('tipo') && !r.url.searchParams.has('dataInicio'));
      expect(sem).toBeDefined();
    });
    await aguardarLinhas(2);
  });

  it('navega entre páginas pedindo page=1&size=10 e voltando a page=0', async () => {
    abrir(massa(12));
    await aguardarLinhas(10);
    expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 1 de 2');
    const usuario = userEvent.setup();

    await usuario.click(screen.getByRole('button', { name: 'Próxima' }));

    await waitFor(() => {
      const lista = ultima(requisicoes('GET', '/api/lancamentos'))?.url.searchParams;
      expect(lista?.get('page')).toBe('1');
      expect(lista?.get('size')).toBe('10');
    });
    await aguardarLinhas(2);
    expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 2 de 2');

    await usuario.click(screen.getByRole('button', { name: 'Anterior' }));

    await waitFor(() => expect(ultima(requisicoes('GET', '/api/lancamentos'))?.url.searchParams.get('page')).toBe('0'));
    await aguardarLinhas(10);
    expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 1 de 2');
  });

  it('edita pelo diálogo modal e atualiza tabela e cartões de resumo', async () => {
    abrir();
    await aguardarLinhas(2);
    const usuario = userEvent.setup();

    await usuario.click(screen.getByRole('button', { name: 'Editar Mercado' }));
    const dialogo = await screen.findByRole('dialog', { name: 'Editar lançamento' });
    const descricao = within(dialogo).getByLabelText('Descrição');
    const valor = within(dialogo).getByLabelText('Valor (R$)');
    expect(descricao).toHaveValue('Mercado');
    await usuario.clear(descricao);
    await usuario.type(descricao, 'Supermercado');
    await usuario.clear(valor);
    await usuario.type(valor, '300');
    await usuario.click(within(dialogo).getByRole('button', { name: 'Salvar alterações' }));

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(await screen.findByTestId('mensagem-sucesso')).toHaveTextContent('Lançamento atualizado com sucesso.');
    expect(await screen.findByText('Supermercado')).toBeInTheDocument();
    await waitFor(() => expect(valorDoCartao('valor-saidas')).toBe('R$ 300,00'));
    expect(valorDoCartao('valor-saldo')).toBe('R$ 700,00');
    expect(ultima(requisicoes('PUT', '/api/lancamentos/2'))?.corpo).toMatchObject({
      descricao: 'Supermercado',
      valor: 300,
    });
  });

  it('exclui após confirmar e volta à página anterior quando a última fica vazia', async () => {
    abrir(massa(11));
    await aguardarLinhas(10);
    const usuario = userEvent.setup();

    await usuario.click(screen.getByRole('button', { name: 'Próxima' }));
    await aguardarLinhas(1);
    expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 2 de 2');

    await usuario.click(screen.getByRole('button', { name: 'Excluir Item 11' }));
    const dialogo = await screen.findByRole('dialog', { name: 'Confirmar exclusão' });
    await usuario.click(within(dialogo).getByRole('button', { name: 'Confirmar' }));

    await waitFor(() => expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 1 de 1'));
    await aguardarLinhas(10);
    expect(screen.getByTestId('mensagem-sucesso')).toHaveTextContent('Lançamento excluído com sucesso.');
    expect(requisicoes('DELETE', '/api/lancamentos/11')).toHaveLength(1);
    expect(screen.queryByText('Item 11')).not.toBeInTheDocument();
  });

  it('não exclui quando o usuário cancela a confirmação', async () => {
    abrir();
    await aguardarLinhas(2);
    const usuario = userEvent.setup();

    await usuario.click(screen.getByRole('button', { name: 'Excluir Mercado' }));
    const dialogo = await screen.findByRole('dialog', { name: 'Confirmar exclusão' });
    await usuario.click(within(dialogo).getByRole('button', { name: 'Cancelar' }));

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(estadoApi.requisicoes.filter((r) => r.metodo === 'DELETE')).toHaveLength(0);
    expect(screen.getAllByTestId('linha-lancamento')).toHaveLength(2);
  });

  it('mostra em mensagem-erro-acao o 422 devolvido ao excluir', async () => {
    abrir();
    await aguardarLinhas(2);
    server.use(
      http.delete('*/api/lancamentos/:id', () =>
        HttpResponse.json(
          { codigo: 'SALDO_INSUFICIENTE', mensagem: 'Não é possível excluir: o saldo ficaria negativo.' },
          { status: 422 },
        ),
      ),
    );
    const usuario = userEvent.setup();

    await usuario.click(screen.getByRole('button', { name: 'Excluir Salário' }));
    const dialogo = await screen.findByRole('dialog', { name: 'Confirmar exclusão' });
    await usuario.click(within(dialogo).getByRole('button', { name: 'Confirmar' }));

    expect(await screen.findByTestId('mensagem-erro-acao')).toHaveTextContent(
      'Não é possível excluir: o saldo ficaria negativo.',
    );
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(screen.getByRole('button', { name: 'Excluir Salário' })).toBeInTheDocument();
  });
});
