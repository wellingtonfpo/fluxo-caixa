package br.edu.ads.fluxocaixa.exception;

import java.util.List;

import br.edu.ads.fluxocaixa.dto.ErroResponse.ErroCampo;

/** Falha de validação de campos detectada no serviço (HTTP 400, código VALIDACAO). */
public class DadosInvalidosException extends RuntimeException {

    private final List<ErroCampo> erros;

    public DadosInvalidosException(String campo, String mensagem) {
        super("Dados inválidos.");
        this.erros = List.of(new ErroCampo(campo, mensagem));
    }

    public List<ErroCampo> getErros() {
        return erros;
    }
}
