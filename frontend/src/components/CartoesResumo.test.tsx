import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { normalizarEspacos, umResumo } from '../test/builders';
import CartoesResumo from './CartoesResumo';

describe('CartoesResumo', () => {
  it('exibe travessões enquanto o resumo não foi carregado (null)', () => {
    render(<CartoesResumo resumo={null} />);

    expect(screen.getByTestId('valor-entradas')).toHaveTextContent('—');
    expect(screen.getByTestId('valor-saidas')).toHaveTextContent('—');
    expect(screen.getByTestId('valor-saldo')).toHaveTextContent('—');
    expect(screen.getByTestId('cartao-saldo')).not.toHaveClass('negativo');
  });

  it('exibe totais e saldo positivo formatados em reais', () => {
    render(<CartoesResumo resumo={umResumo({ totalEntradas: 1234.5, totalSaidas: 200, saldo: 1034.5 })} />);

    expect(normalizarEspacos(screen.getByTestId('valor-entradas').textContent)).toBe('R$ 1.234,50');
    expect(normalizarEspacos(screen.getByTestId('valor-saidas').textContent)).toBe('R$ 200,00');
    expect(normalizarEspacos(screen.getByTestId('valor-saldo').textContent)).toBe('R$ 1.034,50');
    expect(screen.getByTestId('cartao-saldo')).not.toHaveClass('negativo');
  });

  it('marca o cartão de saldo com a classe negativo quando o saldo é menor que zero', () => {
    render(<CartoesResumo resumo={umResumo({ totalEntradas: 0, totalSaidas: 50, saldo: -50 })} />);

    expect(screen.getByTestId('cartao-saldo')).toHaveClass('negativo');
    expect(normalizarEspacos(screen.getByTestId('valor-saldo').textContent)).toBe('-R$ 50,00');
  });

  it('não marca como negativo quando o saldo é exatamente zero', () => {
    render(<CartoesResumo resumo={umResumo({ totalEntradas: 10, totalSaidas: 10, saldo: 0 })} />);

    expect(screen.getByTestId('cartao-saldo')).not.toHaveClass('negativo');
  });

  it('expõe a região com rótulo acessível', () => {
    render(<CartoesResumo resumo={null} />);

    expect(screen.getByRole('region', { name: 'Resumo financeiro' })).toBeInTheDocument();
  });
});
