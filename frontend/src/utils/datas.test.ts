import { afterEach, describe, expect, it, vi } from 'vitest';
import { DATA_MINIMA, DIAS_JANELA_EDICAO, diasEntre, hojeIso, lancamentoFechado } from './datas';

describe('hojeIso', () => {
  it('formata a data local como yyyy-MM-dd com zero à esquerda', () => {
    expect(hojeIso(new Date(2026, 0, 5, 23, 59))).toBe('2026-01-05');
  });

  it('usa o relógio do sistema quando nenhuma data é informada', () => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date(2026, 11, 9, 12, 0, 0));
    expect(hojeIso()).toBe('2026-12-09');
    vi.useRealTimers();
  });
});

describe('diasEntre', () => {
  it.each([
    ['2026-12-09', '2026-12-09', 0],
    ['2026-12-08', '2026-12-09', 1],
    ['2026-12-09', '2026-12-08', -1],
    ['2026-11-09', '2026-12-09', 30],
    ['2025-12-09', '2026-12-09', 365],
    ['2026-02-28', '2026-03-01', 1],
  ])('de %s até %s são %i dias', (inicio, fim, esperado) => {
    expect(diasEntre(inicio, fim)).toBe(esperado);
  });
});

describe('lancamentoFechado (RN-05)', () => {
  const hoje = '2026-12-09';

  afterEach(() => {
    vi.useRealTimers();
  });

  it('expõe a janela de 30 dias e a data mínima', () => {
    expect(DIAS_JANELA_EDICAO).toBe(30);
    expect(DATA_MINIMA).toBe('2000-01-01');
  });

  it('29 dias atrás continua aberto', () => {
    expect(lancamentoFechado('2026-11-10', hoje)).toBe(false);
  });

  it('exatamente 30 dias atrás ainda é permitido (fronteira)', () => {
    expect(lancamentoFechado('2026-11-09', hoje)).toBe(false);
  });

  it('31 dias atrás está fechado', () => {
    expect(lancamentoFechado('2026-11-08', hoje)).toBe(true);
  });

  it('lançamento de hoje está aberto', () => {
    expect(lancamentoFechado(hoje, hoje)).toBe(false);
  });

  it('usa hojeIso() como padrão quando o relógio é fixado', () => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date(2026, 11, 9, 12, 0, 0));
    expect(lancamentoFechado('2026-11-09')).toBe(false);
    expect(lancamentoFechado('2026-11-08')).toBe(true);
  });
});
