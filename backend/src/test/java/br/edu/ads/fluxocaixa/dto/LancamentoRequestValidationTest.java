package br.edu.ads.fluxocaixa.dto;

import static br.edu.ads.fluxocaixa.support.LancamentoTestData.umaEntradaRequest;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

class LancamentoRequestValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void iniciarValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void fecharValidator() {
        if (factory != null) {
            factory.close();
        }
    }

    @Test
    @DisplayName("RN-01: construtor do request deve aparar espaços e quebras das pontas da descrição")
    void deveApararEspacosNasPontasDaDescricaoNoConstrutor() {
        // Arrange & Act
        LancamentoRequest request = umaEntradaRequest()
                .comDescricao(" \t\u2003Salário de dezembro\u2003 \n ")
                .build();

        // Assert
        assertThat(request.descricao()).isEqualTo("Salário de dezembro");
    }

    @Test
    @DisplayName("RN-01: construtor deve preservar descrição nula e Bean Validation deve acusar erro")
    void devePreservarDescricaoNula_quandoDescricaoInformadaForNula() {
        // Arrange
        LancamentoRequest request = umaEntradaRequest().comDescricao(null).build();

        // Act
        Set<ConstraintViolation<LancamentoRequest>> violacoes = validator.validate(request);

        // Assert
        assertThat(request.descricao()).isNull();
        assertThat(violacoes)
                .extracting(v -> v.getPropertyPath().toString())
                .contains("descricao");
    }

    @ParameterizedTest
    @MethodSource("descricoesValidas")
    @DisplayName("RN-01: deve aceitar descrição nos limites válidos de 3 a 100 caracteres após strip")
    void deveAceitarDescricaoNosLimitesValidos(String descricao) {
        // Arrange
        LancamentoRequest request = umaEntradaRequest().comDescricao(descricao).build();

        // Act
        Set<ConstraintViolation<LancamentoRequest>> violacoes = validator.validate(request);

        // Assert
        assertThat(violacoes).isEmpty();
    }

    static Stream<String> descricoesValidas() {
        return Stream.of(
                "Abc",
                "a".repeat(100),
                "  Abc  ",
                "  " + "a".repeat(100) + "  ");
    }

    @ParameterizedTest
    @MethodSource("descricoesInvalidas")
    @DisplayName("RN-01: deve rejeitar descrição fora de 3 a 100 caracteres ou composta apenas por espaços")
    void deveRejeitarDescricaoInvalida(String descricao) {
        // Arrange
        LancamentoRequest request = umaEntradaRequest().comDescricao(descricao).build();

        // Act
        Set<ConstraintViolation<LancamentoRequest>> violacoes = validator.validate(request);

        // Assert
        assertThat(violacoes)
                .isNotEmpty()
                .extracting(v -> v.getPropertyPath().toString())
                .containsExactly("descricao");
    }

    static Stream<String> descricoesInvalidas() {
        return Stream.of(
                "Ab",
                "a".repeat(101),
                "",
                "   ",
                "  Ab  ");
    }

    @ParameterizedTest
    @ValueSource(strings = { "0.01", "10", "10.5", "999999999.99" })
    @DisplayName("RN-02: deve aceitar valores positivos com até 2 casas decimais até o limite máximo")
    void deveAceitarValorNosLimitesValidos(String valorTexto) {
        // Arrange
        LancamentoRequest request = umaEntradaRequest().comValor(valorTexto).build();

        // Act
        Set<ConstraintViolation<LancamentoRequest>> violacoes = validator.validate(request);

        // Assert
        assertThat(violacoes).isEmpty();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = { "0", "0.00", "-0.01", "1000000000.00", "10.999", "0.001" })
    @DisplayName("RN-02: deve rejeitar valor nulo, menor ou igual a zero, acima do máximo ou com mais de 2 casas decimais")
    void deveRejeitarValorInvalido(String valorTexto) {
        // Arrange
        BigDecimal valor = valorTexto == null ? null : new BigDecimal(valorTexto);
        LancamentoRequest request = umaEntradaRequest().comValor(valor).build();

        // Act
        Set<ConstraintViolation<LancamentoRequest>> violacoes = validator.validate(request);

        // Assert
        assertThat(violacoes)
                .isNotEmpty()
                .extracting(v -> v.getPropertyPath().toString())
                .contains("valor");
    }

    @Test
    @DisplayName("RF-01: deve rejeitar requisição quando tipo, categoria ou data forem nulos")
    void deveRejeitarCamposObrigatoriosNulos_quandoTipoCategoriaOuDataForemNulos() {
        // Arrange
        LancamentoRequest request = umaEntradaRequest()
                .comTipo(null)
                .comCategoria(null)
                .comData(null)
                .build();

        // Act
        Set<ConstraintViolation<LancamentoRequest>> violacoes = validator.validate(request);

        // Assert
        assertThat(violacoes)
                .extracting(v -> v.getPropertyPath().toString())
                .containsExactlyInAnyOrder("tipo", "categoria", "data");
    }

    @Test
    @DisplayName("RF-01: deve aceitar requisição completa com todos os campos válidos")
    void deveAceitarRequisicaoCompletaValida() {
        // Arrange
        LancamentoRequest request = umaEntradaRequest().build();

        // Act
        Set<ConstraintViolation<LancamentoRequest>> violacoes = validator.validate(request);

        // Assert
        assertThat(violacoes).isEmpty();
    }
}
