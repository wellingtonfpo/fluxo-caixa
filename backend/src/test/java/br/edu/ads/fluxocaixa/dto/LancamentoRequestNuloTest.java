package br.edu.ads.fluxocaixa.dto;

import static br.edu.ads.fluxocaixa.util.LancamentoRequestBuilder.umLancamento;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

class LancamentoRequestNuloTest {
    private static Validator validator;

    @BeforeAll
    static void criarValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private Set<String> camposInvalidos(LancamentoRequest request) {
        return validator.validate(request).stream()
                .map(violacao -> violacao.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }

    @Test
    @DisplayName("RN-01: descrição ausente (nula) não quebra o construtor e é recusada na validação")
    void deveRecusarDescricao_quandoNula() {
        LancamentoRequest request = umLancamento().comDescricao(null).build();

        assertThat(request.descricao()).isNull();
        assertThat(camposInvalidos(request)).containsExactly("descricao");
    }

    @Test
    @DisplayName("RN-02: valor ausente (nulo) é recusado na validação")
    void deveRecusarValor_quandoNulo() {
        LancamentoRequest request = umLancamento().comValor(null).build();

        assertThat(camposInvalidos(request)).containsExactly("valor");
    }
}
