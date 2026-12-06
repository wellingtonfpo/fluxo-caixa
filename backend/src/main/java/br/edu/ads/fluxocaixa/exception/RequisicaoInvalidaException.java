package br.edu.ads.fluxocaixa.exception;

/** Parâmetros inconsistentes (HTTP 400, código REQUISICAO_INVALIDA). */
public class RequisicaoInvalidaException extends RuntimeException {

    public RequisicaoInvalidaException(String mensagem) {
        super(mensagem);
    }
}
