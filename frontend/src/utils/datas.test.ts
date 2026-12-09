import { describe, expect, it } from 'vitest';
import { lancamentoFechado } from './datas';

const HOJE = '2026-12-09';

describe('RN-05: lancamentoFechado', () => {
  it.each([
    ['2026-12-09', false],
    ['2026-11-09', false],
    ['2026-11-08', true],
  ])('data %s -> fechado = %s', (data, esperado) => {
    expect(lancamentoFechado(data, HOJE)).toBe(esperado);
  });
});
