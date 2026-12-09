import { fireEvent, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import type { FiltrosLancamento } from '../api/tipos';
import FiltrosLancamentos from './FiltrosLancamentos';

function renderizar(filtros: FiltrosLancamento = {}) {
  const onChange = vi.fn();
  render(<FiltrosLancamentos filtros={filtros} onChange={onChange} />);
  return onChange;
}

describe('FiltrosLancamentos', () => {
  it('começa com "Todos" e "Todas" e datas vazias quando não há filtros', () => {
    renderizar();

    expect(screen.getByLabelText('Filtrar por tipo')).toHaveValue('');
    expect(screen.getByLabelText('Filtrar por categoria')).toHaveValue('');
    expect(screen.getByLabelText('Data inicial')).toHaveValue('');
    expect(screen.getByLabelText('Data final')).toHaveValue('');
  });

  it('reflete os filtros recebidos nos campos', () => {
    renderizar({ tipo: 'SAIDA', categoria: 'LAZER', dataInicio: '2026-12-01', dataFim: '2026-12-09' });

    expect(screen.getByLabelText('Filtrar por tipo')).toHaveValue('SAIDA');
    expect(screen.getByLabelText('Filtrar por categoria')).toHaveValue('LAZER');
    expect(screen.getByLabelText('Data inicial')).toHaveValue('2026-12-01');
    expect(screen.getByLabelText('Data final')).toHaveValue('2026-12-09');
  });

  it('notifica a seleção de tipo preservando os demais filtros', async () => {
    const onChange = renderizar({ categoria: 'VENDAS' });

    await userEvent.setup().selectOptions(screen.getByLabelText('Filtrar por tipo'), 'ENTRADA');

    expect(onChange).toHaveBeenCalledWith({ categoria: 'VENDAS', tipo: 'ENTRADA' });
  });

  it('notifica a seleção de categoria', async () => {
    const onChange = renderizar();

    await userEvent.setup().selectOptions(screen.getByLabelText('Filtrar por categoria'), 'ALIMENTACAO');

    expect(onChange).toHaveBeenCalledWith({ categoria: 'ALIMENTACAO' });
  });

  it('notifica a alteração das datas inicial e final', () => {
    const onChange = renderizar();

    fireEvent.change(screen.getByLabelText('Data inicial'), { target: { value: '2026-12-01' } });
    fireEvent.change(screen.getByLabelText('Data final'), { target: { value: '2026-12-09' } });

    expect(onChange).toHaveBeenNthCalledWith(1, { dataInicio: '2026-12-01' });
    expect(onChange).toHaveBeenNthCalledWith(2, { dataFim: '2026-12-09' });
  });

  it('"Limpar filtros" envia um objeto vazio', async () => {
    const onChange = renderizar({ tipo: 'SAIDA', categoria: 'LAZER', dataInicio: '2026-12-01' });

    await userEvent.setup().click(screen.getByRole('button', { name: 'Limpar filtros' }));

    expect(onChange).toHaveBeenCalledWith({});
  });

  it('oferece todas as categorias e os dois tipos como opções', () => {
    renderizar();

    expect(screen.getByLabelText('Filtrar por tipo').querySelectorAll('option')).toHaveLength(3);
    expect(screen.getByLabelText('Filtrar por categoria').querySelectorAll('option')).toHaveLength(9);
  });
});
