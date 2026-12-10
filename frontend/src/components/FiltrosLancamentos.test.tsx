import { fireEvent, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import type { FiltrosLancamento } from '../api/tipos';
import FiltrosLancamentos from './FiltrosLancamentos';

function renderizar(filtros: FiltrosLancamento = {}) {
  const onChange = vi.fn();
  render(<FiltrosLancamentos filtros={filtros} onChange={onChange} />);
  return { onChange, usuario: userEvent.setup() };
}

describe('RF-02: FiltrosLancamentos', () => {
  it('filtra por tipo preservando os outros filtros', async () => {
    const { onChange, usuario } = renderizar({ categoria: 'LAZER' });

    await usuario.selectOptions(screen.getByLabelText('Filtrar por tipo'), 'Saída');

    expect(onChange).toHaveBeenCalledWith({ categoria: 'LAZER', tipo: 'SAIDA' });
  });

  it('filtra por categoria', async () => {
    const { onChange, usuario } = renderizar();

    await usuario.selectOptions(screen.getByLabelText('Filtrar por categoria'), 'Moradia');

    expect(onChange).toHaveBeenCalledWith({ categoria: 'MORADIA' });
  });

  it('filtra por período', () => {
    const { onChange } = renderizar({ dataInicio: '2026-12-01' });

    fireEvent.change(screen.getByLabelText('Data inicial'), { target: { value: '2026-12-02' } });
    fireEvent.change(screen.getByLabelText('Data final'), { target: { value: '2026-12-09' } });

    expect(onChange).toHaveBeenNthCalledWith(1, { dataInicio: '2026-12-02' });
    expect(onChange).toHaveBeenNthCalledWith(2, { dataInicio: '2026-12-01', dataFim: '2026-12-09' });
  });

  it('"Limpar filtros" envia filtros vazios', async () => {
    const { onChange, usuario } = renderizar({ tipo: 'ENTRADA', dataInicio: '2026-12-01' });

    expect(screen.getByLabelText('Filtrar por tipo')).toHaveValue('ENTRADA');
    await usuario.click(screen.getByRole('button', { name: 'Limpar filtros' }));

    expect(onChange).toHaveBeenCalledWith({});
  });
});
