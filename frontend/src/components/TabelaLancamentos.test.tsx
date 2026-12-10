import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { AGORA, umLancamento } from '../test/fabricas';
import TabelaLancamentos from './TabelaLancamentos';

const NBSP = '\u00a0';

describe('RF-07: TabelaLancamentos', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(AGORA);
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  function renderizar(lancamentos = [umLancamento()], onEditar = vi.fn(), onExcluir = vi.fn()) {
    render(<TabelaLancamentos lancamentos={lancamentos} onEditar={onEditar} onExcluir={onExcluir} />);
    return { onEditar, onExcluir };
  }

  it('mostra data dd/MM/yyyy, descrição, categoria, tipo e valor', () => {
    renderizar([umLancamento({ descricao: 'Salário', data: '2026-12-05', categoria: 'SALARIO', valor: 3500 })]);

    const linha = screen.getByTestId('linha-lancamento');
    const celulas = within(linha).getAllByRole('cell');
    expect(celulas[0]).toHaveTextContent('05/12/2026');
    expect(celulas[1]).toHaveTextContent('Salário');
    expect(celulas[2]).toHaveTextContent('Salário');
    expect(celulas[3]).toHaveTextContent('Entrada');
    expect(celulas[4].textContent).toBe(`R$${NBSP}3.500,00`);
  });

  it('mostra saídas com sinal negativo', () => {
    renderizar([umLancamento({ descricao: 'Aluguel', tipo: 'SAIDA', categoria: 'MORADIA', valor: 1200.5 })]);

    const linha = screen.getByTestId('linha-lancamento');
    expect(within(linha).getAllByRole('cell')[4].textContent).toBe(`-R$${NBSP}1.200,50`);
    expect(within(linha).getByText('Saída')).toBeInTheDocument();
    expect(within(linha).getByText('Moradia')).toBeInTheDocument();
  });

  it('mostra "Nenhum lançamento encontrado." quando a lista está vazia', () => {
    renderizar([]);

    expect(screen.getByText('Nenhum lançamento encontrado.')).toBeInTheDocument();
    expect(screen.queryByRole('table')).not.toBeInTheDocument();
  });

  it('RN-05: lançamento com 30 dias tem as ações habilitadas', () => {
    renderizar([umLancamento({ descricao: 'Trinta', data: '2026-11-10' })]);

    expect(screen.getByRole('button', { name: 'Editar Trinta' })).toBeEnabled();
    expect(screen.getByRole('button', { name: 'Excluir Trinta' })).toBeEnabled();
  });

  it('RN-05: lançamento com 31 dias tem as ações desabilitadas com explicação acessível', () => {
    renderizar([umLancamento({ descricao: 'Antigo', data: '2026-11-09' })]);

    const editar = screen.getByRole('button', { name: 'Editar Antigo' });
    const excluir = screen.getByRole('button', { name: 'Excluir Antigo' });
    expect(editar).toBeDisabled();
    expect(excluir).toBeDisabled();
    expect(editar).toHaveAccessibleDescription(/mais de 30 dias/);
    expect(excluir).toHaveAccessibleDescription(/mais de 30 dias/);
  });

  it('chama onEditar e onExcluir com o lançamento da linha', async () => {
    const usuario = userEvent.setup();
    const lancamento = umLancamento({ descricao: 'Mercado' });
    const { onEditar, onExcluir } = renderizar([lancamento]);

    await usuario.click(screen.getByRole('button', { name: 'Editar Mercado' }));
    await usuario.click(screen.getByRole('button', { name: 'Excluir Mercado' }));

    expect(onEditar).toHaveBeenCalledWith(lancamento);
    expect(onExcluir).toHaveBeenCalledWith(lancamento);
  });

  it('renderiza uma linha por lançamento', () => {
    renderizar([umLancamento(), umLancamento(), umLancamento()]);

    expect(screen.getAllByTestId('linha-lancamento')).toHaveLength(3);
  });
});
