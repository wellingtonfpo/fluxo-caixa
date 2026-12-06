package br.edu.ads.fluxocaixa.exception;

/** RN-04. HTTP 422, código SALDO_INSUFICIENTE. */
public class SaldoInsuficienteException extends RuntimeException {

    public SaldoInsuficienteException() {
        super("A operação deixaria o saldo negativo.");
    }
}
