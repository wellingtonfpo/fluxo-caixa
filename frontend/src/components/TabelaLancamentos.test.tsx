import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { normalizarEspacos, umLancamento } from '../test/builders';
import TabelaLancamentos from './TabelaLancamentos';

// Relógio fixo (apenas Date) para tornar a RN-05 determinística; userEvent continua com timers reais.
beforeEach(() => {
  vi.useFakeTimers({ toFake: ['Date'] });
  vi.setSystemTime(new Date(2026, 11, 9, 12, 0, 0));
});

afterEach(() => {
  vi.useRealTimers();
});

describe('TabelaLancamentos', () => {
  it('mostra a mensagem de estado vazio quando não há lançamentos', () => {
    render(<TabelaLancamentos lancamentos={[]} onEditar={() => {}} onExcluir={() => {}} />);

    expect(screen.getByText('Nenhum lançamento encontrado.')).toBeInTheDocument();
    expect(screen.queryByRole('table')).not.toBeInTheDocument();
  });

  it('exibe data, descrição, categoria, tipo e valor de uma entrada', () => {
    render(
      <TabelaLancamentos
        lancamentos={[umLancamento({ descricao: 'Bolo de pote', valor: 1234.5, data: '2026-12-05' })]}
        onEditar={() => {}}
        onExcluir={() => {}}
      />,
    );

    const linha = screen.getByTestId('linha-lancamento');
    expect(linha).toHaveTextContent('05/12/2026');
    expect(linha).toHaveTextContent('Bolo de pote');
    expect(linha).toHaveTextContent('Vendas');
    expect(linha).toHaveTextContent('Entrada');
    expect(normalizarEspacos(linha.textContent)).toContain('R$ 1.234,50');
    expect(normalizarEspacos(linha.textContent)).not.toContain('-R$');
  });

  it('mostra saídas com sinal negativo', () => {
    render(
      <TabelaLancamentos
        lancamentos={[umLancamento({ tipo: 'SAIDA', valor: 50, categoria: 'ALIMENTACAO' })]}
        onEditar={() => {}}
        onExcluir={() => {}}
      />,
    );

    const linha = screen.getByTestId('linha-lancamento');
    expect(linha).toHaveTextContent('Saída');
    expect(linha).toHaveTextContent('Alimentação');
    expect(normalizarEspacos(linha.textContent)).toContain('-R$ 50,00');
  });

  it('renderiza uma linha por lançamento', () => {
    render(
      <TabelaLancamentos
        lancamentos={[umLancamento({ id: 1 }), umLancamento({ id: 2 }), umLancamento({ id: 3 })]}
        onEditar={() => {}}
        onExcluir={() => {}}
      />,
    );

    expect(screen.getAllByTestId('linha-lancamento')).toHaveLength(3);
  });

  it('habilita as ações para lançamentos de até 30 dias (fronteira RN-05)', () => {
    render(
      <TabelaLancamentos
        lancamentos={[
          umLancamento({ id: 1, descricao: 'Hoje', data: '2026-12-09' }),
          umLancamento({ id: 2, descricao: 'Trinta dias', data: '2026-11-09' }),
        ]}
        onEditar={() => {}}
        onExcluir={() => {}}
      />,
    );

    for (const nome of ['Hoje', 'Trinta dias']) {
      expect(screen.getByRole('button', { name: 'Editar ' + nome })).toBeEnabled();
      expect(screen.getByRole('button', { name: 'Excluir ' + nome })).toBeEnabled();
      expect(screen.getByRole('button', { name: 'Editar ' + nome })).not.toHaveAttribute('title');
    }
  });

  it('desabilita as ações, com title explicativo, acima de 30 dias', () => {
    render(
      <TabelaLancamentos
        lancamentos={[umLancamento({ descricao: 'Antigo', data: '2026-11-08' })]}
        onEditar={() => {}}
        onExcluir={() => {}}
      />,
    );

    const editar = screen.getByRole('button', { name: 'Editar Antigo' });
    const excluir = screen.getByRole('button', { name: 'Excluir Antigo' });
    expect(editar).toBeDisabled();
    expect(excluir).toBeDisabled();
    expect(editar).toHaveAttribute('title', expect.stringContaining('mais de 30 dias'));
    expect(excluir).toHaveAttribute('title', expect.stringContaining('mais de 30 dias'));
  });

  it('chama onEditar e onExcluir com o lançamento da linha', async () => {
    const onEditar = vi.fn();
    const onExcluir = vi.fn();
    const alvo = umLancamento({ id: 2, descricao: 'Segundo', data: '2026-12-08' });
    render(
      <TabelaLancamentos
        lancamentos={[umLancamento({ id: 1, descricao: 'Primeiro', data: '2026-12-09' }), alvo]}
        onEditar={onEditar}
        onExcluir={onExcluir}
      />,
    );
    const usuario = userEvent.setup();

    const linha = screen.getAllByTestId('linha-lancamento')[1];
    await usuario.click(within(linha).getByRole('button', { name: 'Editar Segundo' }));
    await usuario.click(within(linha).getByRole('button', { name: 'Excluir Segundo' }));

    expect(onEditar).toHaveBeenCalledWith(alvo);
    expect(onExcluir).toHaveBeenCalledWith(alvo);
  });
});
