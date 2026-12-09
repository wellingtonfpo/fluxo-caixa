import { describe, expect, it } from 'vitest';
import { validarFormulario, type ValoresFormulario } from './validacao';

const HOJE = '2026-12-09';

const valido: ValoresFormulario = {
  descricao: 'Mercado',
  valor: '10,50',
  tipo: 'SAIDA',
  categoria: 'ALIMENTACAO',
  data: '2026-12-01',
};

function errosCom(alteracao: Partial<ValoresFormulario>) {
  return validarFormulario({ ...valido, ...alteracao }, HOJE);
}

describe('RN-01: descrição', () => {
  it.each([
    ['a'.repeat(2), 'deve ter entre 3 e 100 caracteres'],
    ['a'.repeat(3), undefined],
    ['a'.repeat(100), undefined],
    ['a'.repeat(101), 'deve ter entre 3 e 100 caracteres'],
    ['', 'deve ter entre 3 e 100 caracteres'],
    ['   ', 'deve ter entre 3 e 100 caracteres'],
  ])('descrição "%s" -> erro %s', (descricao, esperado) => {
    expect(errosCom({ descricao }).descricao).toBe(esperado);
  });
});

describe('RN-02: valor', () => {
  it.each([
    ['', 'é obrigatório'],
    ['0', 'deve ser maior que zero'],
    ['-1', 'deve ser maior que zero'],
    ['0,01', undefined],
    ['999999999,99', undefined],
    ['1000000000', 'deve ser no máximo 999999999.99'],
    ['10,999', 'informe um número com até 2 casas decimais'],
  ])('valor "%s" -> erro %s', (valor, esperado) => {
    expect(errosCom({ valor }).valor).toBe(esperado);
  });
});

describe('RN-03: data', () => {
  it.each([
    [HOJE, undefined],
    ['2026-12-10', 'não pode ser futura'],
    ['2000-01-01', undefined],
    ['1999-12-31', 'não pode ser anterior a 2000-01-01'],
    ['', 'é obrigatória'],
  ])('data "%s" -> erro %s', (data, esperado) => {
    expect(errosCom({ data }).data).toBe(esperado);
  });
});
