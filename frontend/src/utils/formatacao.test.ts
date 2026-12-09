import { describe, expect, it } from 'vitest';
import { formatarData, formatarMoeda } from './formatacao';

describe('T5 · RF-07 formatação', () => {
  it.each([
    [0, 'R$\u00a00,00'],
    [-0, 'R$\u00a00,00'],
    [1234.5, 'R$\u00a01.234,50'],
    [-12.5, '-R$\u00a012,50'],
  ])('formata %s em reais', (valor, esperado) => {
    expect(formatarMoeda(valor)).toBe(esperado);
  });

  it('formata a data de calendário', () => {
    expect(formatarData('2026-12-05')).toBe('05/12/2026');
  });
});
