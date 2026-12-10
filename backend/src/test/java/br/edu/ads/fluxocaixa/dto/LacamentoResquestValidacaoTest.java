package br.edu.ads.fluxocaixa.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

/**
 * T1: validação do LancamentoRequest sem Spring (RN-01 e RN-02).
 * A data fixa evita LocalDate.now(); RN-03 é do serviço e não é testada aqui.
 */
class LancamentoRequestValidacaoTest {

    private static final LocalDate DATA_FIXA = LocalDate.of(2026, 12, 5);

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

    // ---------- Object mother ----------

    private static LancamentoRequest valido() {
        return requisicao("Salário de dezembro", new BigDecimal("3500.00"));
    }

    private static LancamentoRequest requisicao(String descricao, BigDecimal valor) {
        return new LancamentoRequest(descricao, valor, TipoLancamento.ENTRADA, Categoria.SALARIO, DATA_FIXA);
    }

    private static Set<ConstraintViolation<LancamentoRequest>> validar(LancamentoRequest r) {
        return validator.validate(r);
    }

    private static Set<String> camposInvalidos(LancamentoRequest r) {
        return validar(r).stream()
                .map(v -> v.getPropertyPath().toString())
                .collect(java.util.stream.Collectors.toSet());
    }

    // ---------- Caso base ----------

    @Test
    @DisplayName("RF-01: requisição completa e válida não tem violações")
    void deveAceitarRequisicao_quandoTodosOsCamposSaoValidos() {
        assertThat(validar(valido())).isEmpty();
    }

    // ---------- RN-01: descrição ----------

    @ParameterizedTest(name = "descrição com {0} caracteres é {1}")
    @CsvSource({
            "2,   false",
            "3,   true",
            "100, true",
            "101, false"
    })
    @DisplayName("RN-01: limites de tamanho da descrição (2, 3, 100 e 101)")
    void deveValidarTamanhoDaDescricao_nosLimites(int tamanho, boolean valida) {
        var request = requisicao("a".repeat(tamanho), new BigDecimal("10.00"));

        assertThat(camposInvalidos(request).contains("descricao")).isEqualTo(!valida);
    }

    @ParameterizedTest(name = "descrição \"{0}\" (só vazia ou espaços) é inválida")
    @ValueSource(strings = { "", " ", "     ", "\t", "\n  " })
    @DisplayName("RN-01: descrição vazia ou só com espaços é inválida")
    void deveRecusarDescricao_quandoVaziaOuSoEspacos(String descricao) {
        var request = requisicao(descricao, new BigDecimal("10.00"));

        assertThat(camposInvalidos(request)).contains("descricao");
    }

    @Test
    @DisplayName("RN-01: descrição nula é inválida")
    void deveRecusarDescricao_quandoNula() {
        var request = requisicao(null, new BigDecimal("10.00"));

        assertThat(camposInvalidos(request)).contains("descricao");
    }

    @Test
    @DisplayName("RN-01: strip() no construtor remove espaços das pontas")
    void deveAplicarStrip_naDescricao() {
        var request = requisicao("   Mercado   ", new BigDecimal("10.00"));

        assertThat(request.descricao()).isEqualTo("Mercado");
    }

    @Test
    @DisplayName("RN-01: espaços das pontas não contam no tamanho (\"ab\" cercado de espaços é inválido)")
    void deveContarTamanhoAposStrip_quandoHaEspacosNasPontas() {
        var request = requisicao("   ab   ", new BigDecimal("10.00"));

        assertThat(camposInvalidos(request)).contains("descricao");
    }

    @Test
    @DisplayName("RN-01: descrição de 3 caracteres úteis com espaços nas pontas é válida")
    void deveAceitarDescricao_quandoTemTresCaracteresUteisEEspacosNasPontas() {
        var request = requisicao("  abc  ", new BigDecimal("10.00"));

        assertThat(validar(request)).isEmpty();
        assertThat(request.descricao()).isEqualTo("abc");
    }

    @Test
    @DisplayName("RN-01: espaços internos são preservados")
    void devePreservarEspacosInternos_aoAplicarStrip() {
        var request = requisicao("  Conta de luz  ", new BigDecimal("10.00"));

        assertThat(request.descricao()).isEqualTo("Conta de luz");
    }

    @Test
    @DisplayName("RN-01: mensagem de erro da descrição é a do contrato")
    void deveInformarMensagemDoContrato_quandoDescricaoCurta() {
        var violacoes = validar(requisicao("ab", new BigDecimal("10.00")));

        assertThat(violacoes)
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("deve ter entre 3 e 100 caracteres");
    }

    // ---------- RN-02: valor ----------

    @ParameterizedTest(name = "valor {0} é válido")
    @ValueSource(strings = { "0.01", "1", "10.5", "3500.00", "999999999.99" })
    @DisplayName("RN-02: valores válidos, incluindo os limites 0.01 e 999999999.99")
    void deveAceitarValor_quandoDentroDosLimites(String valor) {
        var request = requisicao("Descrição ok", new BigDecimal(valor));

        assertThat(validar(request)).isEmpty();
    }

    @ParameterizedTest(name = "valor {0} é inválido")
    @ValueSource(strings = { "0", "0.00", "-0.01", "-100", "1000000000.00", "10.999", "0.001", "5.123" })
    @DisplayName("RN-02: valores zero, negativos, acima do máximo ou com mais de 2 casas são recusados")
    void deveRecusarValor_quandoForaDasRegras(String valor) {
        var request = requisicao("Descrição ok", new BigDecimal(valor));

        assertThat(camposInvalidos(request)).containsExactly("valor");
    }

    @Test
    @DisplayName("RN-02: 10.999 é rejeitado, nunca arredondado")
    void deveRejeitarValorComTresCasas_semArredondar() {
        var request = requisicao("Descrição ok", new BigDecimal("10.999"));

        assertThat(validar(request))
                .extracting(ConstraintViolation::getMessage)
                .contains("deve ter no máximo 2 casas decimais");
        assertThat(request.valor()).isEqualByComparingTo("10.999");
    }

    @Test
    @DisplayName("RN-02: valor zero informa a mensagem de maior que zero")
    void deveInformarMensagemDoContrato_quandoValorZero() {
        var violacoes = validar(requisicao("Descrição ok", BigDecimal.ZERO));

        assertThat(violacoes)
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("deve ser maior que zero");
    }

    @Test
    @DisplayName("RN-02: valor nulo é inválido")
    void deveRecusarValor_quandoNulo() {
        var request = requisicao("Descrição ok", null);

        assertThat(camposInvalidos(request)).containsExactly("valor");
    }

    // ---------- Campos obrigatórios (RF-01) ----------

    @Test
    @DisplayName("RF-01: tipo nulo é inválido")
    void deveRecusarRequisicao_quandoTipoNulo() {
        var request = new LancamentoRequest("Descrição ok", new BigDecimal("10.00"), null, Categoria.OUTROS, DATA_FIXA);

        assertThat(camposInvalidos(request)).containsExactly("tipo");
    }

    @Test
    @DisplayName("RF-01: categoria nula é inválida")
    void deveRecusarRequisicao_quandoCategoriaNula() {
        var request = new LancamentoRequest("Descrição ok", new BigDecimal("10.00"), TipoLancamento.SAIDA, null, DATA_FIXA);

        assertThat(camposInvalidos(request)).containsExactly("categoria");
    }

    @Test
    @DisplayName("RF-01: data nula é inválida")
    void deveRecusarRequisicao_quandoDataNula() {
        var request = new LancamentoRequest("Descrição ok", new BigDecimal("10.00"), TipoLancamento.SAIDA, Categoria.OUTROS, null);

        assertThat(camposInvalidos(request)).containsExactly("data");
    }

    @Test
    @DisplayName("RF-01: todos os campos nulos geram uma violação por campo")
    void deveReportarTodosOsCampos_quandoTudoNulo() {
        var request = new LancamentoRequest(null, null, null, null, null);

        assertThat(camposInvalidos(request))
                .containsExactlyInAnyOrder("descricao", "valor", "tipo", "categoria", "data");
    }
}
