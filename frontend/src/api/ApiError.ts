import type { ErroCampo } from './tipos';

/** Erro devolvido pela API (ou falha de rede, com status 0 e codigo "REDE"). */
export class ApiError extends Error {
  readonly status: number;
  readonly codigo: string;
  readonly erros: ErroCampo[];

  constructor(status: number, codigo: string, mensagem: string, erros: ErroCampo[] = []) {
    super(mensagem);
    this.name = 'ApiError';
    this.status = status;
    this.codigo = codigo;
    this.erros = erros;
  }
}
