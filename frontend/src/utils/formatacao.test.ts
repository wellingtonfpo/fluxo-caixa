import { describe, expect, it } from 'vitest';
import { normalizarEspacos } from '../test/builders';
import { formatarData, formatarMoeda } from './formatacao';

describe('formatarMoeda', () => {
  it.each([
    [0, 'R$ 0,00'],
    [1234.5, 'R$ 1.234,50'],
    [0.1, 'R$ 0,10'],
    [999999999.99, 'R$ 999.999.999,99'],
  ])('formata %s como %s (espaço não separável normalizado)', (valor, esperado) => {
    expect(normalizarEspacos(formatarMoeda(valor))).toBe(esperado);
  });

  it('usa espaço não separável (U+00A0) entre o símbolo e o número', () => {
    expect(formatarMoeda(1234.56)).toBe('R$ 1.234,56');
  });

  it('não exibe sinal negativo para -0', () => {
    expect(normalizarEspacos(formatarMoeda(-0))).toBe('R$ 0,00');
  });

  it('formata valores negativos com sinal', () => {
    expect(normalizarEspacos(formatarMoeda(-50))).toBe('-R$ 50,00');
    expect(normalizarEspacos(formatarMoeda(-1234.5))).toBe('-R$ 1.234,50');
  });
});

describe('formatarData', () => {
  it.each([
    ['2026-12-05', '05/12/2026'],
    ['2000-01-01', '01/01/2000'],
    ['1999-12-31', '31/12/1999'],
  ])('converte %s em %s', (iso, esperado) => {
    expect(formatarData(iso)).toBe(esperado);
  });
});
