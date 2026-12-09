package br.edu.ads.fluxocaixa.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.lang.annotation.Annotation;
import java.math.BigDecimal;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import br.edu.ads.fluxocaixa.support.LancamentoFixtures;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

class LancamentoRequestValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void criarValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void fecharValidatorFactory() {
        if (factory != null) {
            factory.close();
        }
    }

    @ParameterizedTest
    @MethodSource("descricoes")
    @DisplayName("V01 | RF-01/RF-04 | RN-01: valida limites da descricao")
    void deveValidarLimitesDaDescricao(String descricao, Class<? extends Annotation> restricao) {
        // Arrange
        var base = LancamentoFixtures.requestValido();
        var request = new LancamentoRequest(descricao, base.valor(), base.tipo(), base.categoria(), base.data());

        // Act
        var violacoes = validator.validate(request);

        // Assert
        if (restricao == null) {
            assertThat(violacoes).isEmpty();
        } else {
            assertThat(violacoes).extracting(v -> v.getPropertyPath().toString(),
                    v -> v.getConstraintDescriptor().getAnnotation().annotationType())
                    .containsExactly(tuple("descricao", restricao));
        }
    }

    static Stream<Arguments> descricoes() {
        return Stream.of(Arguments.of(null, NotNull.class), Arguments.of("", Size.class),
                Arguments.of("   ", Size.class), Arguments.of("a".repeat(2), Size.class),
                Arguments.of("a".repeat(3), null), Arguments.of("a".repeat(100), null),
                Arguments.of("a".repeat(101), Size.class));
    }

    @ParameterizedTest
    @MethodSource("valores")
    @DisplayName("V02 | RF-01/RF-04 | RN-02: valida limites monetarios")
    void deveValidarLimitesDoValor(String valor, Class<? extends Annotation> restricao) {
        // Arrange
        var base = LancamentoFixtures.requestValido();
        var request = new LancamentoRequest(base.descricao(), valor == null ? null : new BigDecimal(valor),
                base.tipo(), base.categoria(), base.data());

        // Act
        var violacoes = validator.validate(request);

        // Assert
        if (restricao == null) {
            assertThat(violacoes).isEmpty();
        } else {
            assertThat(violacoes).extracting(v -> v.getPropertyPath().toString(),
                    v -> v.getConstraintDescriptor().getAnnotation().annotationType())
                    .containsExactly(tuple("valor", restricao));
        }
    }

    static Stream<Arguments> valores() {
        return Stream.of(Arguments.of(null, NotNull.class), Arguments.of("-0.01", DecimalMin.class),
                Arguments.of("0", DecimalMin.class), Arguments.of("0.01", null),
                Arguments.of("999999999.99", null), Arguments.of("1000000000.00", DecimalMax.class),
                Arguments.of("10.999", Digits.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"descricao", "valor", "tipo", "categoria", "data"})
    @DisplayName("V03 | RF-01/RF-04 | RN-01/RN-02 e modelo: exige todos os campos")
    void deveRecusarCampoObrigatorioNulo(String campo) {
        // Arrange
        var base = LancamentoFixtures.requestValido();
        var request = new LancamentoRequest(
                campo.equals("descricao") ? null : base.descricao(),
                campo.equals("valor") ? null : base.valor(),
                campo.equals("tipo") ? null : base.tipo(),
                campo.equals("categoria") ? null : base.categoria(),
                campo.equals("data") ? null : base.data());

        // Act
        var violacoes = validator.validate(request);

        // Assert
        assertThat(violacoes).extracting(v -> v.getPropertyPath().toString(),
                v -> v.getConstraintDescriptor().getAnnotation().annotationType())
                .containsExactly(tuple(campo, NotNull.class));
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 100})
    @DisplayName("V04 | RF-01/RF-04 | RN-01: valida descricao depois de aparar")
    void deveValidarDescricaoAposRemoverEspacosNasExtremidades(int tamanho) {
        // Arrange
        var base = LancamentoFixtures.requestValido();
        String descricaoEsperada = "a".repeat(tamanho);
        var request = new LancamentoRequest("  " + descricaoEsperada + "  ", base.valor(),
                base.tipo(), base.categoria(), base.data());

        // Act
        var violacoes = validator.validate(request);

        // Assert
        assertThat(request.descricao()).isEqualTo(descricaoEsperada);
        if (tamanho == 2) {
            assertThat(violacoes).extracting(v -> v.getPropertyPath().toString(),
                    v -> v.getConstraintDescriptor().getAnnotation().annotationType())
                    .containsExactly(tuple("descricao", Size.class));
        } else {
            assertThat(violacoes).isEmpty();
        }
    }

    @Test
    @DisplayName("V05 | RF-01/RF-04 | RN-01: preserva espacos internos")
    void devePreservarEspacosInternosDaDescricao() {
        // Arrange
        var base = LancamentoFixtures.requestValido();

        // Act
        var request = new LancamentoRequest("  Conta  de luz  ", base.valor(), base.tipo(),
                base.categoria(), base.data());
        var violacoes = validator.validate(request);

        // Assert
        assertThat(request.descricao()).isEqualTo("Conta  de luz");
        assertThat(violacoes).isEmpty();
    }

    @Test
    @DisplayName("V06 | RF-01/RF-04 | RN-02: rejeita casas excedentes sem arredondar")
    void deveRejeitarValorComTresCasasSemArredondar() {
        // Arrange
        var base = LancamentoFixtures.requestValido();

        // Act
        var request = new LancamentoRequest(base.descricao(), new BigDecimal("10.999"),
                base.tipo(), base.categoria(), base.data());
        var violacoes = validator.validate(request);

        // Assert
        assertThat(violacoes).extracting(v -> v.getPropertyPath().toString(),
                v -> v.getConstraintDescriptor().getAnnotation().annotationType())
                .containsExactly(tuple("valor", Digits.class));
        assertThat(request.valor()).isEqualByComparingTo("10.999");
    }
}
