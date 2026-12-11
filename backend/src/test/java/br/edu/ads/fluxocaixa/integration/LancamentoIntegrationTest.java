package br.edu.ads.fluxocaixa.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import br.edu.ads.fluxocaixa.repository.LancamentoRepository;

@SpringBootTest(properties = "spring.main.allow-bean-definition-overriding=true")
@AutoConfigureMockMvc
@Import(LancamentoIntegrationTest.ClockFixoConfiguracao.class)
class LancamentoIntegrationTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 6);
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private LancamentoRepository repository;

    @Autowired
    private ObjectMapper objectMapper;

    @TestConfiguration
    static class ClockFixoConfiguracao {
        @Bean
        @Primary
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-06T15:00:00Z"), FUSO);
        }
    }

    @BeforeEach
    void limparBase() {
        repository.deleteAllInBatch();
    }

    private String entrada(String descricao, String valor, LocalDate data) {
        return """
                {"descricao":"%s","valor":%s,"tipo":"ENTRADA","categoria":"SALARIO","data":"%s"}
                """.formatted(descricao, valor, data);
    }

    private String saida(String descricao, String valor, LocalDate data) {
        return """
                {"descricao":"%s","valor":%s,"tipo":"SAIDA","categoria":"ALIMENTACAO","data":"%s"}
                """.formatted(descricao, valor, data);
    }

    private long criar(String json) throws Exception {
        MvcResult resultado = mvc.perform(post("/api/lancamentos")
                        .contentType("application/json").content(json))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode corpo = objectMapper.readTree(resultado.getResponse().getContentAsString());
        return corpo.get("id").longValue();
    }

    @Test
    @DisplayName("RF-01 / RF-03 / RF-04 / RF-05: fluxo CRUD completo deve preservar criadoEm e excluir")
    void fluxoCrudCompletoDevePreservarCriadoEmEExcluir() throws Exception {
        long id = criar(entrada("Salário", "100.00", HOJE));
        MvcResult criado = mvc.perform(get("/api/lancamentos/" + id))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode antes = objectMapper.readTree(criado.getResponse().getContentAsString());

        mvc.perform(put("/api/lancamentos/" + id)
                        .contentType("application/json")
                        .content(entrada("Salário atualizado", "120.00", HOJE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descricao").value("Salário atualizado"))
                .andExpect(jsonPath("$.valor").value(120.00))
                .andExpect(jsonPath("$.criadoEm").value(antes.get("criadoEm").textValue()));

        mvc.perform(delete("/api/lancamentos/" + id))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/lancamentos/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
    }

    @Test
    @DisplayName("RF-06: evolução do saldo em múltiplas operações deve refletir no resumo")
    void evolucaoDoSaldoEmMultiplasOperacoesDeveConferirResumo() throws Exception {
        criar(entrada("Salário", "100.00", HOJE));
        criar(saida("Mercado", "40.00", HOJE));

        mvc.perform(get("/api/lancamentos/resumo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEntradas").value(100.00))
                .andExpect(jsonPath("$.totalSaidas").value(40.00))
                .andExpect(jsonPath("$.saldo").value(60.00));
    }

    @Test
    @DisplayName("RN-04: entrada e saída zerando saldo são aceitas e saída de 0.01 é recusada com 422")
    void entradaECobrancaAteZeroDevemSerAceitasSaidaUmCentavoDeveSerRecusada() throws Exception {
        criar(entrada("Salário", "100.00", HOJE));
        criar(saida("Aluguel", "100.00", HOJE));

        mvc.perform(post("/api/lancamentos").contentType("application/json")
                        .content(saida("Erro", "0.01", HOJE)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));
        assertThat(repository.count()).isEqualTo(2);
    }

    @Test
    @DisplayName("RN-04: DELETE e PUT que deixam saldo negativo devem retornar 422 SALDO_INSUFICIENTE")
    void deleteEPutDevemImpederSaldoNegativo() throws Exception {
        long entrada = criar(entrada("Salário", "100.00", HOJE));
        long saida = criar(saida("Mercado", "80.00", HOJE));

        mvc.perform(delete("/api/lancamentos/" + entrada))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));

        mvc.perform(put("/api/lancamentos/" + saida)
                        .contentType("application/json")
                        .content(saida("Mercado", "120.00", HOJE)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));
    }

    @Test
    @DisplayName("RN-05: com Clock fixo, 30 dias permite edição e 31 dias retorna 422 LANCAMENTO_FECHADO")
    void limiteDe30DiasPermitidoE31DiasFechado() throws Exception {
        LocalDate limite30 = HOJE.minusDays(30);
        LocalDate limite31 = HOJE.minusDays(31);
        long aberto = criar(entrada("Dentro da janela", "50.00", limite30));
        long fechado = criar(entrada("Fora da janela", "50.00", limite31));

        mvc.perform(put("/api/lancamentos/" + aberto)
                        .contentType("application/json")
                        .content(entrada("Dentro atualizado", "60.00", limite30)))
                .andExpect(status().isOk());

        mvc.perform(delete("/api/lancamentos/" + fechado))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("LANCAMENTO_FECHADO"));
    }

    @Test
    @DisplayName("RN-01 / RN-02: descrição deve ser aparada ao salvar e valor com 3 casas decimais deve retornar 400")
    void trimERn02DevemSerIntegrados() throws Exception {
        String jsonValidoComEspacos = """
                {"descricao":"  Salário mensal  ","valor":100.00,"tipo":"ENTRADA","categoria":"SALARIO","data":"2026-12-06"}
                """;
        mvc.perform(post("/api/lancamentos").contentType("application/json").content(jsonValidoComEspacos))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.descricao").value("Salário mensal"));

        String jsonComTresCasas = """
                {"descricao":"  Salário mensal  ","valor":100.001,"tipo":"ENTRADA","categoria":"SALARIO","data":"2026-12-06"}
                """;
        mvc.perform(post("/api/lancamentos").contentType("application/json").content(jsonComTresCasas))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACAO"));
    }

    @Test
    @DisplayName("RF-02: filtros combinados por tipo, categoria e período devem ser aplicados sobre massa real")
    void filtrosCombinadosDevemSerAplicadosSobreMassaReal() throws Exception {
        criar(entrada("Salário janeiro", "100.00", LocalDate.of(2026, 1, 15)));
        criar(saida("Mercado janeiro", "20.00", LocalDate.of(2026, 1, 20)));
        criar(entrada("Salário fevereiro", "200.00", LocalDate.of(2026, 2, 10)));

        mvc.perform(get("/api/lancamentos")
                        .param("tipo", "ENTRADA")
                        .param("categoria", "SALARIO")
                        .param("dataInicio", "2026-01-01")
                        .param("dataFim", "2026-01-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.conteudo", hasSize(1)))
                .andExpect(jsonPath("$.conteudo[0].descricao").value("Salário janeiro"));
    }

    @Test
    @DisplayName("RF-02 / RN-07: listagem deve paginar e ordenar por data DESC e id DESC em empate")
    void paginacaoOrdenacaoEDesempateDevemSeguirRn07() throws Exception {
        for (int i = 1; i <= 10; i++) {
            criar(entrada("Antigo " + i, "10.00", HOJE.minusDays(i)));
        }
        criar(entrada("Empate primeiro", "10.00", HOJE));
        criar(entrada("Empate segundo", "10.00", HOJE));

        mvc.perform(get("/api/lancamentos").param("page", "0").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(12))
                .andExpect(jsonPath("$.totalPaginas").value(3))
                .andExpect(jsonPath("$.conteudo", hasSize(5)))
                .andExpect(jsonPath("$.conteudo[0].descricao").value("Empate segundo"))
                .andExpect(jsonPath("$.conteudo[1].descricao").value("Empate primeiro"))
                .andExpect(jsonPath("$.conteudo[2].descricao").value("Antigo 1"));

        mvc.perform(get("/api/lancamentos").param("page", "2").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo", hasSize(2)))
                .andExpect(jsonPath("$.conteudo[0].descricao").value("Antigo 9"))
                .andExpect(jsonPath("$.conteudo[1].descricao").value("Antigo 10"));
    }

    @Test
    @DisplayName("RF-06 / RN-06: resumo deve respeitar apenas período e ignorar tipo, categoria, page e size")
    void resumoFiltradoDeveIgnorarTipoCategoriaPageESize() throws Exception {
        criar(entrada("Janeiro", "100.00", LocalDate.of(2026, 1, 10)));
        criar(saida("Fevereiro", "30.00", LocalDate.of(2026, 2, 10)));

        mvc.perform(get("/api/lancamentos/resumo")
                        .param("dataInicio", "2026-01-01")
                        .param("dataFim", "2026-01-31")
                        .param("tipo", "SAIDA")
                        .param("categoria", "ALIMENTACAO")
                        .param("page", "8")
                        .param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEntradas").value(100.00))
                .andExpect(jsonPath("$.totalSaidas").value(0.00))
                .andExpect(jsonPath("$.saldo").value(100.00));
    }

    @Test
    @DisplayName("Apoio E2E: POST /api/test/reset deve retornar 404 fora do perfil e2e")
    void resetDeveRetornar404ForaDoPerfilE2e() throws Exception {
        mvc.perform(post("/api/test/reset"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
    }
}
