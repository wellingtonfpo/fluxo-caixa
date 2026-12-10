import { HOJE, valoresValidos } from '../test/fabricas';
import { converterValor, paraEntrada, validarFormulario } from './validacao';

describe('converterValor', () => {
  it.each([
    ['10', 10],
    ['10,5', 10.5],
    ['10.55', 10.55],
    ['  7,00  ', 7],
    ['-3', -3],
  ])('converte "%s" em %s', (texto, esperado) => {
    expect(converterValor(texto)).toBe(esperado);
  });

  it.each(['10,999', '1.234,56', 'abc', '', '10,'])('recusa "%s"', (texto) => {
    expect(converterValor(texto)).toBeNull();
  });
});

describe('validarFormulario', () => {
  it('devolve objeto vazio quando tudo é válido', () => {
    expect(validarFormulario(valoresValidos(), HOJE)).toEqual({});
  });

  describe('RN-01: descrição', () => {
    it.each([
      ['a'.repeat(2), true],
      ['a'.repeat(3), false],
      ['a'.repeat(100), false],
      ['a'.repeat(101), true],
      ['', true],
      ['     ', true],
      ['  ab  ', true],
      ['  abc  ', false],
    ])('descrição "%s" tem erro? %s', (descricao, temErro) => {
      const erros = validarFormulario(valoresValidos({ descricao }), HOJE);
      expect(erros.descricao !== undefined).toBe(temErro);
    });

    it('mostra a mesma mensagem do back-end', () => {
      expect(validarFormulario(valoresValidos({ descricao: 'ab' }), HOJE).descricao).toBe(
        'deve ter entre 3 e 100 caracteres',
      );
    });
  });

  describe('RN-02: valor', () => {
    it.each([
      ['', 'é obrigatório'],
      ['0', 'deve ser maior que zero'],
      ['-5', 'deve ser maior que zero'],
      ['1000000000,00', 'deve ser no máximo 999999999.99'],
      ['10,999', 'informe um número com até 2 casas decimais'],
    ])('valor "%s" gera o erro "%s"', (valor, mensagem) => {
      expect(validarFormulario(valoresValidos({ valor }), HOJE).valor).toBe(mensagem);
    });

    it.each(['0,01', '999999999,99'])('valor limite "%s" é aceito', (valor) => {
      expect(validarFormulario(valoresValidos({ valor }), HOJE).valor).toBeUndefined();
    });
  });

  describe('RN-03: data', () => {
    it.each([
      ['2026-12-10', undefined],
      ['2026-12-09', undefined],
      ['2000-01-01', undefined],
      ['2026-12-11', 'não pode ser futura'],
      ['1999-12-31', 'não pode ser anterior a 2000-01-01'],
      ['', 'é obrigatória'],
    ])('data "%s" gera %s', (data, mensagem) => {
      expect(validarFormulario(valoresValidos({ data }), HOJE).data).toBe(mensagem);
    });
  });

  it('RF-01: tipo e categoria são obrigatórios', () => {
    const erros = validarFormulario(valoresValidos({ tipo: '', categoria: '' }), HOJE);
    expect(erros).toEqual({ tipo: 'é obrigatório', categoria: 'é obrigatória' });
  });
});

describe('paraEntrada', () => {
  it('RN-01/RN-02: normaliza descrição aparada e valor com vírgula em número', () => {
    const entrada = paraEntrada(valoresValidos({ descricao: '  Mercado  ', valor: '12,34', tipo: 'SAIDA' }));
    expect(entrada).toEqual({
      descricao: 'Mercado',
      valor: 12.34,
      tipo: 'SAIDA',
      categoria: 'SALARIO',
      data: HOJE,
    });
  });
});
