import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { umResumo } from '../test/fabricas';
import CartoesResumo from './CartoesResumo';

describe('RF-07 / RF-06: cartões de resumo', () => {
  it('mostra "—" nos três cartões enquanto não há resumo', () => {
    render(<CartoesResumo resumo={null} />);

    expect(screen.getByTestId('valor-entradas')).toHaveTextContent('—');
    expect(screen.getByTestId('valor-saidas')).toHaveTextContent('—');
    expect(screen.getByTestId('valor-saldo')).toHaveTextContent('—');
  });

  it('formata os valores em reais (entradas, saídas e saldo)', () => {
    render(<CartoesResumo resumo={umResumo({ totalEntradas: 3500, totalSaidas: 1200.5, saldo: 2299.5 })} />);

    // Entre "R$" e o número existe um espaço não separável; \s o reconhece.
    expect(screen.getByTestId('valor-entradas')).toHaveTextContent(/^R\$\s3\.500,00$/);
    expect(screen.getByTestId('valor-saidas')).toHaveTextContent(/^R\$\s1\.200,50$/);
    expect(screen.getByTestId('valor-saldo')).toHaveTextContent(/^R\$\s2\.299,50$/);
  });

  it('destaca o cartão de saldo apenas quando o saldo é negativo', () => {
    const { rerender } = render(<CartoesResumo resumo={umResumo({ totalSaidas: 50, saldo: -50 })} />);
    expect(screen.getByTestId('cartao-saldo')).toHaveClass('negativo');

    rerender(<CartoesResumo resumo={umResumo({ totalEntradas: 50, saldo: 50 })} />);
    expect(screen.getByTestId('cartao-saldo')).not.toHaveClass('negativo');

    // saldo zero não é negativo
    rerender(<CartoesResumo resumo={umResumo()} />);
    expect(screen.getByTestId('cartao-saldo')).not.toHaveClass('negativo');
  });
});
