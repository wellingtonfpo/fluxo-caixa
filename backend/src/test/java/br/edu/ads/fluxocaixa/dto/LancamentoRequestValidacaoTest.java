package br.edu.ads.fluxocaixa.dto;

import static br.edu.ads.fluxocaixa.util.LancamentoRequestBuilder.umLancamento;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

class LancamentoRequestValidacaoTest {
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

    @ParameterizedTest(name = "descrição com {0} caracteres -> válida = {1}")
    @CsvSource({ "2,false", "3,true", "100,true", "101,false" })
    @DisplayName("RN-01: descrição deve ter entre 3 e 100 caracteres (valores-limite)")
    void deveValidarTamanhoDaDescricao_nosValoresLimite(int tamanho, boolean valida) {
        LancamentoRequest request = umLancamento().comDescricao("a".repeat(tamanho)).build();

        Set<String> invalidos = camposInvalidos(request);

        assertThat(invalidos.contains("descricao")).isEqualTo(!valida);
    }

    @ParameterizedTest(name = "descrição \"{0}\" é inválida")
    @ValueSource(strings = { "", "     " })
    @DisplayName("RN-01: descrição vazia ou só com espaços é inválida")
    void deveRecusarDescricao_quandoVaziaOuSoComEspacos(String descricao) {
        LancamentoRequest request = umLancamento().comDescricao(descricao).build();

        Set<String> invalidos = camposInvalidos(request);

        assertThat(invalidos).contains("descricao");
    }

    @Test
    @DisplayName("RN-01: descrição é aparada (strip) no construtor do record")
    void deveApararDescricao_quandoTemEspacosNasPontas() {
        LancamentoRequest request = umLancamento().comDescricao("   Mercado   ").build();

        assertThat(request.descricao()).isEqualTo("Mercado");
    }

    @ParameterizedTest(name = "valor {0} -> válido = {1}")
    @CsvSource({
            "0, false",
            "0.01, true",
            "999999999.99, true",
            "1000000000.00, false",
            "10.999, false"
    })
    @DisplayName("RN-02: valor positivo, até 999.999.999,99 e com no máximo 2 casas (valores-limite)")
    void deveValidarValor_nosValoresLimite(String valor, boolean valido) {
        LancamentoRequest request = umLancamento().comValor(valor).build();

        Set<String> invalidos = camposInvalidos(request);

        assertThat(invalidos.contains("valor")).isEqualTo(!valido);
    }
}
