import { fireEvent, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import type { FiltrosLancamento } from '../api/tipos';
import FiltrosLancamentos from './FiltrosLancamentos';

function renderizar(filtros: FiltrosLancamento = {}) {
  const onChange = vi.fn();
  render(<FiltrosLancamentos filtros={filtros} onChange={onChange} />);
  return { onChange, user: userEvent.setup() };
}

describe('FiltrosLancamentos (RF-02)', () => {
  it('altera o tipo mantendo os demais filtros', async () => {
    const { onChange, user } = renderizar({ categoria: 'LAZER' });

    await user.selectOptions(screen.getByLabelText('Filtrar por tipo'), 'Saída');

    expect(onChange).toHaveBeenCalledWith({ categoria: 'LAZER', tipo: 'SAIDA' });
  });

  it('altera a categoria', async () => {
    const { onChange, user } = renderizar();

    await user.selectOptions(screen.getByLabelText('Filtrar por categoria'), 'Moradia');

    expect(onChange).toHaveBeenCalledWith({ categoria: 'MORADIA' });
  });

  it('altera o período', () => {
    const { onChange } = renderizar({ tipo: 'ENTRADA' });

    fireEvent.change(screen.getByLabelText('Data inicial'), { target: { value: '2026-12-01' } });
    fireEvent.change(screen.getByLabelText('Data final'), { target: { value: '2026-12-10' } });

    expect(onChange).toHaveBeenNthCalledWith(1, { tipo: 'ENTRADA', dataInicio: '2026-12-01' });
    expect(onChange).toHaveBeenNthCalledWith(2, { tipo: 'ENTRADA', dataFim: '2026-12-10' });
  });

  it('"Limpar filtros" zera todos os filtros', async () => {
    const { onChange, user } = renderizar({ tipo: 'SAIDA', categoria: 'LAZER', dataInicio: '2026-12-01' });

    await user.click(screen.getByRole('button', { name: 'Limpar filtros' }));

    expect(onChange).toHaveBeenCalledWith({});
  });
});
