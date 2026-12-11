import { HOJE, valoresValidos } from '../test/fabricas';
import { converterValor, paraEntrada, validarFormulario } from './validacao';

describe('converterValor', () => {
  it.each([
    ['10', 10],
    ['10,5', 10.5],
    ['10.55', 10.55],
    ['  7,01  ', 7.01],
  ])('converte "%s" em %s', (texto, esperado) => {
    expect(converterValor(texto)).toBe(esperado);
  });

  it.each(['10,999', '1.234,56', 'abc', '', '10,'])('devolve null para "%s"', (texto) => {
    expect(converterValor(texto)).toBeNull();
  });
});

describe('validarFormulario', () => {
  it('devolve objeto vazio quando tudo é válido', () => {
    expect(validarFormulario(valoresValidos(), HOJE)).toEqual({});
  });

  describe('RN-01: descrição', () => {
    it.each([
      ['abc', 3],
      ['a'.repeat(100), 100],
      ['   abc   ', 3],
    ])('aceita "%s" (%i caracteres após trim)', (descricao) => {
      expect(validarFormulario(valoresValidos({ descricao }), HOJE).descricao).toBeUndefined();
    });

    it.each([
      ['', 'vazia'],
      ['     ', 'só espaços'],
      ['ab', '2 caracteres'],
      ['a'.repeat(101), '101 caracteres'],
    ])('recusa "%s" (%s)', (descricao) => {
      expect(validarFormulario(valoresValidos({ descricao }), HOJE).descricao).toBe(
        'deve ter entre 3 e 100 caracteres',
      );
    });
  });

  describe('RN-02: valor', () => {
    it.each(['0,01', '999999999,99', '10.5'])('aceita %s', (valor) => {
      expect(validarFormulario(valoresValidos({ valor }), HOJE).valor).toBeUndefined();
    });

    it.each([
      ['', 'é obrigatório'],
      ['0', 'deve ser maior que zero'],
      ['-5', 'deve ser maior que zero'],
      ['1000000000,00', 'deve ser no máximo 999999999.99'],
      ['10,999', 'informe um número com até 2 casas decimais'],
      ['dez reais', 'informe um número com até 2 casas decimais'],
    ])('recusa "%s" com "%s"', (valor, mensagem) => {
      expect(validarFormulario(valoresValidos({ valor }), HOJE).valor).toBe(mensagem);
    });
  });

  describe('RN-03: data', () => {
    it.each([HOJE, '2026-12-09', '2000-01-01'])('aceita %s', (data) => {
      expect(validarFormulario(valoresValidos({ data }), HOJE).data).toBeUndefined();
    });

    it.each([
      ['2026-12-11', 'não pode ser futura'],
      ['1999-12-31', 'não pode ser anterior a 2000-01-01'],
      ['', 'é obrigatória'],
    ])('recusa "%s" com "%s"', (data, mensagem) => {
      expect(validarFormulario(valoresValidos({ data }), HOJE).data).toBe(mensagem);
    });
  });

  it('exige tipo e categoria', () => {
    const erros = validarFormulario(valoresValidos({ tipo: '', categoria: '' }), HOJE);

    expect(erros).toEqual({ tipo: 'é obrigatório', categoria: 'é obrigatória' });
  });
});

describe('paraEntrada', () => {
  it('normaliza descrição (trim) e valor (vírgula vira número)', () => {
    expect(paraEntrada(valoresValidos({ descricao: '  Mercado  ', valor: '1234,5' }))).toEqual({
      descricao: 'Mercado',
      valor: 1234.5,
      tipo: 'SAIDA',
      categoria: 'ALIMENTACAO',
      data: HOJE,
    });
  });
});
