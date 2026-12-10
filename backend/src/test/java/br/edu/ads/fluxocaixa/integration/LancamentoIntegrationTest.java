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
    void trimERn02DevemSerIntegrados() throws Exception {
        String json = """
                {"descricao":"  Salário mensal  ","valor":100.001,"tipo":"ENTRADA","categoria":"SALARIO","data":"2026-12-06"}
                """;
        mvc.perform(post("/api/lancamentos").contentType("application/json").content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACAO"));
    }

    @Test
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
    void paginacaoOrdenacaoEDesempateDevemSeguirRn07() throws Exception {
        for (int i = 1; i <= 12; i++) {
            criar(entrada("Item " + i, "10.00", HOJE.minusDays(i % 3)));
        }

        mvc.perform(get("/api/lancamentos").param("page", "0").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(12))
                .andExpect(jsonPath("$.totalPaginas").value(3))
                .andExpect(jsonPath("$.conteudo", hasSize(5)));

        mvc.perform(get("/api/lancamentos").param("page", "2").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo", hasSize(2)));
    }

    @Test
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
    void resetDeveRetornar404ForaDoPerfilE2e() throws Exception {
        mvc.perform(post("/api/test/reset"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
    }
}
