import { formatarData, formatarMoeda } from './formatacao';

const NBSP = '\u00a0';

describe('RF-07: formatarMoeda', () => {
  it.each([
    [0, `R$${NBSP}0,00`],
    [1234.5, `R$${NBSP}1.234,50`],
    [0.1 + 0.2, `R$${NBSP}0,30`],
    [999999999.99, `R$${NBSP}999.999.999,99`],
  ])('formata %s como %s', (valor, esperado) => {
    expect(formatarMoeda(valor)).toBe(esperado);
  });

  it('formata valores negativos com o sinal antes do símbolo', () => {
    expect(formatarMoeda(-1234.5)).toBe(`-R$${NBSP}1.234,50`);
  });

  it('não mostra "-R$ 0,00" para menos zero', () => {
    expect(formatarMoeda(-0)).toBe(`R$${NBSP}0,00`);
  });
});

describe('RF-07: formatarData', () => {
  it('converte yyyy-MM-dd em dd/MM/yyyy', () => {
    expect(formatarData('2026-12-05')).toBe('05/12/2026');
  });

  it('preserva o dia mesmo no limite do ano (sem efeito de fuso horário)', () => {
    expect(formatarData('2000-01-01')).toBe('01/01/2000');
  });
});
