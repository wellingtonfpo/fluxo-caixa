import { diasEntre, hojeIso, lancamentoFechado } from './datas';

describe('RN-03: hojeIso', () => {
  it('formata a data local com dois dígitos no mês e no dia', () => {
    expect(hojeIso(new Date(2026, 0, 5, 23, 59))).toBe('2026-01-05');
  });

  it('usa o relógio atual quando nenhuma data é informada', () => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date(2026, 11, 10, 8, 0));
    try {
      expect(hojeIso()).toBe('2026-12-10');
    } finally {
      vi.useRealTimers();
    }
  });
});

describe('RN-05: diasEntre', () => {
  it.each([
    ['2026-12-10', '2026-12-10', 0],
    ['2026-11-10', '2026-12-10', 30],
    ['2026-12-31', '2027-01-01', 1],
    ['2024-02-28', '2024-03-01', 2],
    ['2026-12-10', '2026-12-09', -1],
  ])('de %s até %s são %i dias', (inicio, fim, esperado) => {
    expect(diasEntre(inicio, fim)).toBe(esperado);
  });
});

describe('RN-05: lancamentoFechado', () => {
  const hoje = '2026-12-10';

  it.each([
    ['2026-12-10', false],
    ['2026-11-10', false],
    ['2026-11-09', true],
  ])('lançamento de %s está fechado? %s', (data, fechado) => {
    expect(lancamentoFechado(data, hoje)).toBe(fechado);
  });
});
