import { describe, expect, it } from 'vitest';
import { formatarData, formatarMoeda } from './formatacao';

const NBSP = ' ';

describe('formatarMoeda', () => {
  it.each([
    [0, `R$${NBSP}0,00`],
    [-0, `R$${NBSP}0,00`],
    [1234.5, `R$${NBSP}1.234,50`],
  ])('formata %s como %s', (valor, esperado) => {
    expect(formatarMoeda(valor)).toBe(esperado);
  });
});

describe('formatarData', () => {
  it('converte 2026-12-05 para 05/12/2026', () => {
    expect(formatarData('2026-12-05')).toBe('05/12/2026');
  });
});
