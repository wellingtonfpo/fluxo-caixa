package br.edu.ads.fluxocaixa.dto;

import java.util.List;

public record ErroResponse(int status, String codigo, String mensagem, List<ErroCampo> erros) {

    public record ErroCampo(String campo, String mensagem) {
    }

    public static ErroResponse de(int status, String codigo, String mensagem) {
        return new ErroResponse(status, codigo, mensagem, List.of());
    }
}
