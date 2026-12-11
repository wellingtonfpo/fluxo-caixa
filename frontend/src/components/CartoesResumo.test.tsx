import { render, screen } from '@testing-library/react';
import { semNbsp, umResumo } from '../test/fabricas';
import CartoesResumo from './CartoesResumo';

describe('CartoesResumo (RF-06 / RF-07)', () => {
  it('mostra entradas, saídas e saldo formatados em reais', () => {
    render(<CartoesResumo resumo={umResumo({ totalEntradas: 3500, totalSaidas: 1200.5, saldo: 2299.5 })} />);

    expect(semNbsp(screen.getByTestId('valor-entradas').textContent)).toBe('R$ 3.500,00');
    expect(semNbsp(screen.getByTestId('valor-saidas').textContent)).toBe('R$ 1.200,50');
    expect(semNbsp(screen.getByTestId('valor-saldo').textContent)).toBe('R$ 2.299,50');
  });

  it('destaca o saldo negativo do período como erro', () => {
    render(<CartoesResumo resumo={umResumo({ totalSaidas: 75, saldo: -75 })} />);

    expect(screen.getByTestId('cartao-saldo')).toHaveClass('negativo');
    expect(semNbsp(screen.getByTestId('valor-saldo').textContent)).toBe('-R$ 75,00');
  });

  it('não destaca saldo zero', () => {
    render(<CartoesResumo resumo={umResumo()} />);

    expect(screen.getByTestId('cartao-saldo')).not.toHaveClass('negativo');
  });

  it('mostra travessão enquanto o resumo não chegou', () => {
    render(<CartoesResumo resumo={null} />);

    expect(screen.getByRole('region', { name: 'Resumo financeiro' })).toBeInTheDocument();
    expect(screen.getByTestId('valor-saldo')).toHaveTextContent('—');
  });
});
