import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { AGORA, semNbsp, umLancamento, umaSaida } from '../test/fabricas';
import TabelaLancamentos from './TabelaLancamentos';

describe('TabelaLancamentos (RF-02 / RF-07)', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(AGORA); // hoje = 10/12/2026
  });
  afterEach(() => {
    vi.useRealTimers();
  });

  function renderizar(lancamentos = [umLancamento()]) {
    const onEditar = vi.fn();
    const onExcluir = vi.fn();
    render(<TabelaLancamentos lancamentos={lancamentos} onEditar={onEditar} onExcluir={onExcluir} />);
    return { onEditar, onExcluir };
  }

  it('mostra data dd/MM/yyyy, descrição, categoria, tipo e valor', () => {
    renderizar([umLancamento({ data: '2026-12-05', valor: 3500 })]);

    const linha = screen.getByTestId('linha-lancamento');
    const celulas = within(linha).getAllByRole('cell');
    expect(celulas[0]).toHaveTextContent('05/12/2026');
    expect(celulas[1]).toHaveTextContent('Salário de dezembro');
    expect(celulas[2]).toHaveTextContent('Salário');
    expect(celulas[3]).toHaveTextContent('Entrada');
    expect(semNbsp(celulas[4].textContent)).toBe('R$ 3.500,00');
  });

  it('mostra saídas com sinal negativo', () => {
    renderizar([umaSaida({ valor: 1200.5 })]);

    const celulas = within(screen.getByTestId('linha-lancamento')).getAllByRole('cell');
    expect(celulas[3]).toHaveTextContent('Saída');
    expect(semNbsp(celulas[4].textContent)).toBe('-R$ 1.200,50');
  });

  it('RN-05: desabilita Editar e Excluir com explicação quando o lançamento tem mais de 30 dias', () => {
    renderizar([umLancamento({ descricao: 'Antigo', data: '2026-11-09' })]);

    const editar = screen.getByRole('button', { name: 'Editar Antigo' });
    const excluir = screen.getByRole('button', { name: 'Excluir Antigo' });
    expect(editar).toBeDisabled();
    expect(excluir).toBeDisabled();
    expect(editar).toHaveAccessibleDescription(/mais de 30 dias/);
  });

  it('RN-05: com exatamente 30 dias as ações continuam habilitadas e disparam os callbacks', async () => {
    const lancamento = umLancamento({ descricao: 'Recente', data: '2026-11-10' });
    const { onEditar, onExcluir } = renderizar([lancamento]);
    const user = userEvent.setup();

    await user.click(screen.getByRole('button', { name: 'Editar Recente' }));
    await user.click(screen.getByRole('button', { name: 'Excluir Recente' }));

    expect(onEditar).toHaveBeenCalledWith(lancamento);
    expect(onExcluir).toHaveBeenCalledWith(lancamento);
  });

  it('mostra "Nenhum lançamento encontrado." quando a lista está vazia', () => {
    renderizar([]);

    expect(screen.getByText('Nenhum lançamento encontrado.')).toBeInTheDocument();
    expect(screen.queryByRole('table')).not.toBeInTheDocument();
  });
});
