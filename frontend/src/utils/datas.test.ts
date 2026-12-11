import { diasEntre, hojeIso, lancamentoFechado } from './datas';

describe('datas', () => {
  it('hojeIso devolve a data local no formato yyyy-MM-dd', () => {
    expect(hojeIso(new Date(2026, 0, 5, 23, 59))).toBe('2026-01-05');
  });

  it('diasEntre conta dias corridos, inclusive atravessando meses e anos', () => {
    expect(diasEntre('2026-11-10', '2026-12-10')).toBe(30);
    expect(diasEntre('2025-12-31', '2026-01-01')).toBe(1);
    expect(diasEntre('2026-12-10', '2026-12-09')).toBe(-1);
  });
});

describe('RN-05: lancamentoFechado', () => {
  const hoje = '2026-12-10';

  it.each([
    ['2026-12-10', 0, false],
    ['2026-11-10', 30, false],
    ['2026-11-09', 31, true],
    ['2025-12-10', 365, true],
  ])('lançamento de %s (%i dias) -> fechado = %s', (data, _dias, esperado) => {
    expect(lancamentoFechado(data, hoje)).toBe(esperado);
  });

  it('usa a data de hoje do navegador quando não recebe "hoje"', () => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date(2026, 11, 10, 12));
    try {
      expect(lancamentoFechado('2026-11-09')).toBe(true);
      expect(lancamentoFechado('2026-11-10')).toBe(false);
    } finally {
      vi.useRealTimers();
    }
  });
});
