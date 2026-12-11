import { semNbsp } from '../test/fabricas';
import { formatarData, formatarMoeda } from './formatacao';

describe('formatarMoeda (RF-07: valores em reais)', () => {
  it.each([
    [0, 'R$ 0,00'],
    [1234.5, 'R$ 1.234,50'],
    [0.1 + 0.2, 'R$ 0,30'],
    [999999999.99, 'R$ 999.999.999,99'],
    [-50, '-R$ 50,00'],
    [-1234.56, '-R$ 1.234,56'],
  ])('formata %s como "%s"', (valor, esperado) => {
    expect(semNbsp(formatarMoeda(valor))).toBe(esperado);
  });

  it('usa espaço não separável entre R$ e o número', () => {
    expect(formatarMoeda(1)).toBe('R$ 1,00');
  });

  it('não exibe "-R$ 0,00" para zero negativo', () => {
    expect(semNbsp(formatarMoeda(-0))).toBe('R$ 0,00');
  });
});

describe('formatarData', () => {
  it('converte yyyy-MM-dd em dd/MM/yyyy', () => {
    expect(formatarData('2026-12-05')).toBe('05/12/2026');
  });

  it('não sofre com fuso horário na virada do ano', () => {
    expect(formatarData('2000-01-01')).toBe('01/01/2000');
  });
});
