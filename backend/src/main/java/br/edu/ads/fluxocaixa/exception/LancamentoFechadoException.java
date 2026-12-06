package br.edu.ads.fluxocaixa.exception;

/** RN-05. HTTP 422, código LANCAMENTO_FECHADO. */
public class LancamentoFechadoException extends RuntimeException {

    public LancamentoFechadoException(int dias) {
        super("Lançamentos com mais de " + dias + " dias não podem ser alterados nem excluídos.");
    }
}
