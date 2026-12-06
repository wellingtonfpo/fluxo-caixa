package br.edu.ads.fluxocaixa.exception;

/** HTTP 404, código NAO_ENCONTRADO. */
public class LancamentoNaoEncontradoException extends RuntimeException {

    public LancamentoNaoEncontradoException(Long id) {
        super("Lançamento " + id + " não encontrado.");
    }
}
