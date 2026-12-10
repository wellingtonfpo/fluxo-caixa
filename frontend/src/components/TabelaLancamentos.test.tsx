import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { umLancamento } from '../test/fabricas';
import TabelaLancamentos from './TabelaLancamentos';

describe('RF-07 / RN-05: tabela de lançamentos', () => {
  beforeEach(() => {
    // Congela só o Date (o userEvent continua funcionando): "hoje" = 09/12/2026.
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date(2026, 11, 9, 12));
  });
  afterEach(() => vi.useRealTimers());

  it('mostra "Nenhum lançamento encontrado." quando a lista está vazia', () => {
    render(<TabelaLancamentos lancamentos={[]} onEditar={vi.fn()} onExcluir={vi.fn()} />);

    expect(screen.getByText('Nenhum lançamento encontrado.')).toBeInTheDocument();
    expect(screen.queryByRole('table')).not.toBeInTheDocument();
  });

  it('exibe a data como dd/MM/yyyy e a categoria com o rótulo amigável', () => {
    render(
      <TabelaLancamentos
        lancamentos={[umLancamento({ data: '2026-12-05', categoria: 'SALARIO' })]}
        onEditar={vi.fn()}
        onExcluir={vi.fn()}
      />,
    );

    const linha = screen.getByTestId('linha-lancamento');
    expect(within(linha).getByText('05/12/2026')).toBeInTheDocument();
    expect(within(linha).getByText('Salário')).toBeInTheDocument();
    expect(within(linha).queryByText('SALARIO')).not.toBeInTheDocument();
  });

  it('mostra a saída com sinal negativo e a entrada sem sinal', () => {
    render(
      <TabelaLancamentos
        lancamentos={[
          umLancamento({ descricao: 'Mercado', tipo: 'SAIDA', categoria: 'ALIMENTACAO', valor: 50 }),
          umLancamento({ descricao: 'Venda', tipo: 'ENTRADA', categoria: 'VENDAS', valor: 100 }),
        ]}
        onEditar={vi.fn()}
        onExcluir={vi.fn()}
      />,
    );

    const [saida, entrada] = screen.getAllByTestId('linha-lancamento');
    expect(within(saida).getByText(/^-R\$\s50,00$/)).toBeInTheDocument();
    expect(within(entrada).getByText(/^R\$\s100,00$/)).toBeInTheDocument();
    expect(within(entrada).queryByText(/-R\$/)).not.toBeInTheDocument();
  });

  it('RN-05: com 31 dias o lançamento está fechado (Editar e Excluir desabilitados, com explicação)', () => {
    render(
      <TabelaLancamentos
        lancamentos={[umLancamento({ descricao: 'Aluguel', data: '2026-11-08' })]}
        onEditar={vi.fn()}
        onExcluir={vi.fn()}
      />,
    );

    const editar = screen.getByRole('button', { name: 'Editar Aluguel' });
    const excluir = screen.getByRole('button', { name: 'Excluir Aluguel' });
    expect(editar).toBeDisabled();
    expect(excluir).toBeDisabled();
    expect(editar).toHaveAttribute('title', expect.stringContaining('30 dias'));
    expect(excluir).toHaveAttribute('title', expect.stringContaining('30 dias'));
  });

  it('RN-05: com exatamente 30 dias o lançamento ainda está aberto', () => {
    render(
      <TabelaLancamentos
        lancamentos={[umLancamento({ descricao: 'Aluguel', data: '2026-11-09' })]}
        onEditar={vi.fn()}
        onExcluir={vi.fn()}
      />,
    );

    const editar = screen.getByRole('button', { name: 'Editar Aluguel' });
    expect(editar).toBeEnabled();
    expect(editar).not.toHaveAttribute('title');
    expect(screen.getByRole('button', { name: 'Excluir Aluguel' })).toBeEnabled();
  });

  it('clicar em "Excluir Mercado" chama onExcluir com o lançamento certo', async () => {
    const user = userEvent.setup();
    const onExcluir = vi.fn();
    const mercado = umLancamento({ descricao: 'Mercado', tipo: 'SAIDA', categoria: 'ALIMENTACAO', valor: 50 });
    const outro = umLancamento({ descricao: 'Venda', data: '2026-12-01' });
    render(<TabelaLancamentos lancamentos={[outro, mercado]} onEditar={vi.fn()} onExcluir={onExcluir} />);

    await user.click(screen.getByRole('button', { name: 'Excluir Mercado' }));

    expect(onExcluir).toHaveBeenCalledTimes(1);
    expect(onExcluir).toHaveBeenCalledWith(mercado);
  });

  it('clicar em "Editar Mercado" chama onEditar com o lançamento certo', async () => {
    const user = userEvent.setup();
    const onEditar = vi.fn();
    const mercado = umLancamento({ descricao: 'Mercado', tipo: 'SAIDA', categoria: 'ALIMENTACAO', valor: 50 });
    render(<TabelaLancamentos lancamentos={[mercado]} onEditar={onEditar} onExcluir={vi.fn()} />);

    await user.click(screen.getByRole('button', { name: 'Editar Mercado' }));

    expect(onEditar).toHaveBeenCalledWith(mercado);
  });
});
