package br.edu.ads.fluxocaixa.dto;

import static br.edu.ads.fluxocaixa.support.LancamentoBuilder.umLancamento;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

/** T1 – regras de campo do LancamentoRequest (RN-01 e RN-02) com o Validator do Jakarta, sem Spring. */
class LancamentoRequestValidacaoTest {

    private static ValidatorFactory fabrica;
    private static Validator validator;

    @BeforeAll
    static void criarValidator() {
        fabrica = Validation.buildDefaultValidatorFactory();
        validator = fabrica.getValidator();
    }

    @AfterAll
    static void fecharFabrica() {
        fabrica.close();
    }

    private static Set<String> camposInvalidos(LancamentoRequest req) {
        return validator.validate(req).stream()
                .map(v -> v.getPropertyPath().toString())
                .collect(java.util.stream.Collectors.toSet());
    }

    private static Set<String> mensagens(LancamentoRequest req, String campo) {
        return validator.validate(req).stream()
                .filter(v -> v.getPropertyPath().toString().equals(campo))
                .map(ConstraintViolation::getMessage)
                .collect(java.util.stream.Collectors.toSet());
    }

    @Nested
    @DisplayName("RN-01: descrição")
    class Descricao {

        @ParameterizedTest(name = "aceita descrição com {0} caracteres")
        @ValueSource(ints = { 3, 4, 50, 99, 100 })
        void deveAceitarDescricao_quandoTamanhoEntre3e100(int tamanho) {
            var req = umLancamento().comDescricao("a".repeat(tamanho)).buildRequest();

            assertThat(camposInvalidos(req)).isEmpty();
        }

        @ParameterizedTest(name = "recusa descrição \"{0}\"")
        @ValueSource(strings = { "", "   ", "ab", "  ab  " })
        void deveRecusarDescricao_quandoVaziaSoEspacosOuCurta(String descricao) {
            var req = umLancamento().comDescricao(descricao).buildRequest();

            assertThat(mensagens(req, "descricao")).containsExactly("deve ter entre 3 e 100 caracteres");
        }

        @Test
        void deveRecusarDescricao_quandoTem101Caracteres() {
            var req = umLancamento().comDescricao("a".repeat(101)).buildRequest();

            assertThat(mensagens(req, "descricao")).containsExactly("deve ter entre 3 e 100 caracteres");
        }

        @Test
        void deveAceitarDescricao_quando100CaracteresMaisEspacosNasPontas() {
            var req = umLancamento().comDescricao("  " + "a".repeat(100) + "  ").buildRequest();

            assertThat(camposInvalidos(req)).isEmpty();
        }

        @Test
        void deveApararDescricao_noConstrutorDoRecord() {
            var req = umLancamento().comDescricao("  Aluguel  ").buildRequest();

            assertThat(req.descricao()).isEqualTo("Aluguel");
        }

        @Test
        void deveRecusarDescricaoNula_comMensagemDeObrigatoria() {
            var req = umLancamento().comDescricao(null).buildRequest();

            assertThat(mensagens(req, "descricao")).containsExactly("é obrigatória");
        }
    }

    @Nested
    @DisplayName("RN-02: valor")
    class Valor {

        @ParameterizedTest(name = "aceita valor {0}")
        @ValueSource(strings = { "0.01", "10.5", "10.99", "999999999.99" })
        void deveAceitarValor_quandoPositivoAteOMaximoComAte2Casas(String valor) {
            var req = umLancamento().comValor(valor).buildRequest();

            assertThat(camposInvalidos(req)).isEmpty();
        }

        @ParameterizedTest(name = "recusa valor {0}: {1}")
        @CsvSource(delimiter = '|', value = {
                "0              | deve ser maior que zero",
                "0.00           | deve ser maior que zero",
                "-0.01          | deve ser maior que zero",
                "1000000000.00  | deve ser no máximo 999999999.99",
                "10.999         | deve ter no máximo 2 casas decimais",
                "0.001          | deve ter no máximo 2 casas decimais"
        })
        void deveRecusarValor_quandoForaDosLimitesOuComMaisDe2Casas(String valor, String mensagemEsperada) {
            var req = umLancamento().comValor(valor).buildRequest();

            assertThat(mensagens(req, "valor")).contains(mensagemEsperada);
        }

        @Test
        @DisplayName("RN-02: 10.999 é rejeitado, nunca arredondado")
        void naoDeveArredondarValor_quandoTemTresCasas() {
            var req = umLancamento().comValor("10.999").buildRequest();

            assertThat(req.valor()).isEqualByComparingTo("10.999");
            assertThat(camposInvalidos(req)).containsExactly("valor");
        }
    }

    @Test
    @DisplayName("RF-01: campos obrigatórios ausentes geram uma violação por campo")
    void deveApontarCadaCampoObrigatorio_quandoAusente() {
        var req = new LancamentoRequest(null, null, null, null, null);

        assertThat(camposInvalidos(req)).containsExactlyInAnyOrder("descricao", "valor", "tipo", "categoria", "data");
    }
}
