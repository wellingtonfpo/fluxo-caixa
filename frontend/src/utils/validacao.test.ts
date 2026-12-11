import { describe, expect, it } from 'vitest';
import { entrada, hoje } from '../test/dados';
import { validarFormulario, type ValoresFormulario } from './validacao';

function validar(campos: Partial<ValoresFormulario>) {
  return validarFormulario({ ...entrada(), valor: '100', ...campos }, hoje);
}

describe('T5 · RN-01 descrição', () => {
  it.each(['', '   ', ' ab ', 'a'.repeat(101)])('rejeita descrição %j', (descricao) => {
    expect(validar({ descricao })).toEqual({ descricao: 'deve ter entre 3 e 100 caracteres' });
  });
  it.each([' abc ', 'a'.repeat(100)])('aceita descrição %j', (descricao) => {
    expect(validar({ descricao })).toEqual({});
  });
});

describe('T5 · RN-02 valor', () => {
  it.each(['0,01', '999999999.99'])('aceita %s', (valor) => {
    expect(validar({ valor })).toEqual({});
  });
  it.each([
    ['', 'é obrigatório'],
    ['0', 'deve ser maior que zero'],
    ['-0,01', 'deve ser maior que zero'],
    ['10.999', 'informe um número com até 2 casas decimais'],
    ['1000000000.00', 'deve ser no máximo 999999999.99'],
  ])('rejeita %j', (valor, mensagem) => {
    expect(validar({ valor })).toEqual({ valor: mensagem });
  });
});

describe('T5 · RN-03 data', () => {
  it.each([hoje, '2026-12-08', '2000-01-01'])('aceita %s', (data) => {
    expect(validar({ data })).toEqual({});
  });
  it.each([
    ['', 'é obrigatória'],
    ['2026-12-10', 'não pode ser futura'],
    ['1999-12-31', 'não pode ser anterior a 2000-01-01'],
  ])('rejeita %j', (data, mensagem) => {
    expect(validar({ data })).toEqual({ data: mensagem });
  });
});
