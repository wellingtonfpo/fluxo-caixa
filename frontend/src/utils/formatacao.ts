const formatadorMoeda = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });

/** 1234.5 vira "R$ 1.234,50" (o espaço entre o símbolo e o número é um espaço não separável). */
export function formatarMoeda(valor: number): string {
  // evita "-R$ 0,00" para -0
  return formatadorMoeda.format(valor === 0 ? 0 : valor);
}

/** "2026-12-05" vira "05/12/2026". Não usa Date, para não sofrer com fuso horário. */
export function formatarData(iso: string): string {
  const [ano, mes, dia] = iso.split('-');
  return `${dia}/${mes}/${ano}`;
}
