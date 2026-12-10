import { render, screen } from '@testing-library/react';
import { umResumo } from '../test/fabricas';
import CartoesResumo from './CartoesResumo';

const NBSP = '\u00a0';

describe('RF-07: CartoesResumo', () => {
  it('mostra entradas, saídas e saldo formatados em reais', () => {
    render(<CartoesResumo resumo={umResumo({ totalEntradas: 3500, totalSaidas: 1200.5, saldo: 2299.5 })} />);

    expect(screen.getByTestId('valor-entradas').textContent).toBe(`R$${NBSP}3.500,00`);
    expect(screen.getByTestId('valor-saidas').textContent).toBe(`R$${NBSP}1.200,50`);
    expect(screen.getByTestId('valor-saldo').textContent).toBe(`R$${NBSP}2.299,50`);
    expect(screen.getByTestId('cartao-saldo')).not.toHaveClass('negativo');
  });

  it('destaca o saldo negativo do período como erro', () => {
    render(<CartoesResumo resumo={umResumo({ totalSaidas: 80, saldo: -80 })} />);

    expect(screen.getByTestId('cartao-saldo')).toHaveClass('negativo');
    expect(screen.getByTestId('valor-saldo').textContent).toBe(`-R$${NBSP}80,00`);
  });

  it('mostra um traço enquanto o resumo não chegou', () => {
    render(<CartoesResumo resumo={null} />);

    expect(screen.getByRole('region', { name: 'Resumo financeiro' })).toBeInTheDocument();
    expect(screen.getByTestId('valor-saldo')).toHaveTextContent('—');
  });
});
