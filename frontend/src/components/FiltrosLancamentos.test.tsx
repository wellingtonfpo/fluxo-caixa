import { fireEvent, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import type { FiltrosLancamento } from '../api/tipos';
import FiltrosLancamentos from './FiltrosLancamentos';

function renderizar(filtros: FiltrosLancamento = {}) {
  const onChange = vi.fn();
  render(<FiltrosLancamentos filtros={filtros} onChange={onChange} />);
  return { onChange, user: userEvent.setup() };
}

describe('RF-02 / RF-07: filtros da listagem', () => {
  it('escolher "Saída" em "Filtrar por tipo" chama onChange mantendo os outros filtros', async () => {
    const { onChange, user } = renderizar({ categoria: 'LAZER', dataInicio: '2026-12-01' });

    await user.selectOptions(screen.getByLabelText('Filtrar por tipo'), 'SAIDA');

    expect(onChange).toHaveBeenCalledWith({ categoria: 'LAZER', dataInicio: '2026-12-01', tipo: 'SAIDA' });
  });

  it('alterar "Data inicial" e "Data final" chama onChange com dataInicio e dataFim', () => {
    const { onChange } = renderizar({ tipo: 'ENTRADA' });

    // Campos controlados com value fixo: fireEvent.change é a forma direta de simular a escolha da data.
    fireEvent.change(screen.getByLabelText('Data inicial'), { target: { value: '2026-12-01' } });
    expect(onChange).toHaveBeenLastCalledWith({ tipo: 'ENTRADA', dataInicio: '2026-12-01' });

    fireEvent.change(screen.getByLabelText('Data final'), { target: { value: '2026-12-31' } });
    expect(onChange).toHaveBeenLastCalledWith({ tipo: 'ENTRADA', dataFim: '2026-12-31' });
  });

  it('"Limpar filtros" chama onChange com objeto vazio', async () => {
    const { onChange, user } = renderizar({ tipo: 'SAIDA', categoria: 'MORADIA', dataFim: '2026-12-31' });

    await user.click(screen.getByRole('button', { name: 'Limpar filtros' }));

    expect(onChange).toHaveBeenCalledWith({});
  });
});
