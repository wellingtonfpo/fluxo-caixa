import { describe, expect, it } from 'vitest';
import { valoresValidos } from '../test/builders';
import { converterValor, paraEntrada, validarFormulario, VALOR_MAXIMO } from './validacao';

const HOJE = '2026-12-09';

function validar(sobrescritas: Parameters<typeof valoresValidos>[0]) {
  return validarFormulario(valoresValidos({ data: HOJE, ...sobrescritas }), HOJE);
}

describe('converterValor', () => {
  it.each([
    ['10', 10],
    ['10,5', 10.5],
    ['10.5', 10.5],
    ['10,99', 10.99],
    ['0,01', 0.01],
    ['  25,00  ', 25],
    ['-5', -5],
  ])('converte "%s" em %s', (texto, esperado) => {
    expect(converterValor(texto)).toBe(esperado);
  });

  it.each([['10,999'], ['10.001'], ['1.234,56'], ['1,234.56'], [''], ['abc'], ['10,'], ['1e3']])(
    'rejeita "%s" (3 casas, milhar ou texto inválido)',
    (texto) => {
      expect(converterValor(texto)).toBeNull();
    },
  );
});

describe('validarFormulario', () => {
  it('não devolve erros para um formulário válido', () => {
    expect(validar({})).toEqual({});
  });

  describe('descrição (RN-01)', () => {
    it.each([
      [2, true],
      [3, false],
      [100, false],
      [101, true],
    ])('com %i caracteres: erro = %s', (tamanho, comErro) => {
      const erros = validar({ descricao: 'a'.repeat(tamanho) });
      expect(Boolean(erros.descricao)).toBe(comErro);
    });

    it('ignora espaços nas pontas ao medir o tamanho', () => {
      expect(validar({ descricao: '  ab  ' }).descricao).toBeDefined();
      expect(validar({ descricao: '  abc  ' }).descricao).toBeUndefined();
    });

    it('recusa descrição vazia ou só com espaços', () => {
      expect(validar({ descricao: '' }).descricao).toBeDefined();
      expect(validar({ descricao: '     ' }).descricao).toBeDefined();
    });
  });

  describe('valor (RN-02)', () => {
    it('é obrigatório', () => {
      expect(validar({ valor: '' }).valor).toBe('é obrigatório');
      expect(validar({ valor: '   ' }).valor).toBe('é obrigatório');
    });

    it.each([['0'], ['0,00'], ['-0,01'], ['-10']])('recusa "%s" (não positivo)', (valor) => {
      expect(validar({ valor }).valor).toBe('deve ser maior que zero');
    });

    it.each([['10,999'], ['0.001'], ['abc']])('recusa "%s" (formato inválido)', (valor) => {
      expect(validar({ valor }).valor).toBe('informe um número com até 2 casas decimais');
    });

    it.each([['0,01'], ['10'], ['10,5'], ['999999999.99']])('aceita "%s"', (valor) => {
      expect(validar({ valor }).valor).toBeUndefined();
    });

    it('recusa valor acima do máximo', () => {
      expect(VALOR_MAXIMO).toBe(999999999.99);
      expect(validar({ valor: '1000000000.00' }).valor).toContain('no máximo');
    });
  });

  describe('tipo e categoria', () => {
    it('exigem seleção', () => {
      const erros = validar({ tipo: '', categoria: '' });
      expect(erros.tipo).toBe('é obrigatório');
      expect(erros.categoria).toBe('é obrigatória');
    });
  });

  describe('data (RN-03)', () => {
    it('é obrigatória', () => {
      expect(validar({ data: '' }).data).toBe('é obrigatória');
    });

    it('aceita hoje e recusa amanhã', () => {
      expect(validar({ data: HOJE }).data).toBeUndefined();
      expect(validar({ data: '2026-12-10' }).data).toBe('não pode ser futura');
    });

    it('aceita 2000-01-01 e recusa 1999-12-31', () => {
      expect(validar({ data: '2000-01-01' }).data).toBeUndefined();
      expect(validar({ data: '1999-12-31' }).data).toContain('anterior a 2000-01-01');
    });
  });

  it('acumula erros de vários campos de uma vez', () => {
    const erros = validarFormulario({ descricao: '', valor: '', tipo: '', categoria: '', data: '' }, HOJE);
    expect(Object.keys(erros).sort()).toEqual(['categoria', 'data', 'descricao', 'tipo', 'valor']);
  });
});

describe('paraEntrada', () => {
  it('apara a descrição e converte o valor para número', () => {
    const entrada = paraEntrada(valoresValidos({ descricao: '  Bolo  ', valor: '10,5', data: HOJE }));
    expect(entrada).toEqual({
      descricao: 'Bolo',
      valor: 10.5,
      tipo: 'ENTRADA',
      categoria: 'VENDAS',
      data: HOJE,
    });
  });
});
