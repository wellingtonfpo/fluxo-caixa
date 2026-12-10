package br.edu.ads.fluxocaixa;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

/**
 * T4: aplicação completa (controlador, serviço, repositório e H2 reais). Só o Clock é substituído.
 * @Transactional faz rollback ao fim de cada teste, mantendo-os independentes.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(LancamentoAplicacaoCompletaTest.RelogioFixo.class)
class LancamentoAplicacaoCompletaTest {

    /** "Hoje" fixo: 2026-12-10, meio-dia em America/Sao_Paulo. */
    static final LocalDate HOJE = LocalDate.of(2026, 12, 10);

    @TestConfiguration
    static class RelogioFixo {
        @Bean
        @Primary
        Clock clockFixo() {
            return Clock.fixed(Instant.parse("2026-12-10T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
        }
    }

    @Autowired
    MockMvc mvc;

    // ---------- Helpers ----------

    private static String corpo(String descricao, String valor, String tipo, String categoria, LocalDate data) {
        return """
                {"descricao":"%s","valor":%s,"tipo":"%s","categoria":"%s","data":"%s"}
                """.formatted(descricao, valor, tipo, categoria, data);
    }

    private ResultActions enviar(String json) throws Exception {
        return mvc.perform(post("/api/lancamentos").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long criar(String descricao, String valor, String tipo, String categoria, LocalDate data) throws Exception {
        String resposta = enviar(corpo(descricao, valor, tipo, categoria, data))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(resposta, "$.id")).longValue();
    }

    private ResultActions editar(long id, String json) throws Exception {
        return mvc.perform(put("/api/lancamentos/" + id).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private void esperarSaldo(String saldo) throws Exception {
        mvc.perform(get("/api/lancamentos/resumo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(Double.parseDouble(saldo)));
    }

    // ---------- Cenários ----------

    @Test
    @DisplayName("RF-01/RF-03: cria um lançamento, recebe Location e consegue consultá-lo pelo id")
    void deveCriarEConsultarLancamento() throws Exception {
        String resposta = enviar(corpo("  Salário de dezembro  ", "3500.00", "ENTRADA", "SALARIO", HOJE))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.descricao").value("Salário de dezembro"))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(resposta, "$.id")).longValue();

        mvc.perform(get("/api/lancamentos/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.valor").value(3500.00))
                .andExpect(jsonPath("$.tipo").value("ENTRADA"))
                .andExpect(jsonPath("$.categoria").value("SALARIO"))
                .andExpect(jsonPath("$.data").value(HOJE.toString()))
                .andExpect(jsonPath("$.criadoEm").exists());
    }

    @Test
    @DisplayName("RF-04: edita um lançamento existente e a consulta reflete os novos valores")
    void deveEditarLancamento() throws Exception {
        long id = criar("Freela", "500.00", "ENTRADA", "VENDAS", HOJE);

        editar(id, corpo("Freela revisado", "750.50", "ENTRADA", "VENDAS", HOJE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descricao").value("Freela revisado"));

        mvc.perform(get("/api/lancamentos/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valor").value(750.50));
    }

    @Test
    @DisplayName("RF-05: exclui um lançamento e a consulta seguinte devolve 404 NAO_ENCONTRADO")
    void deveExcluirLancamento() throws Exception {
        long id = criar("Bônus", "200.00", "ENTRADA", "OUTROS", HOJE);

        mvc.perform(delete("/api/lancamentos/" + id)).andExpect(status().isNoContent());

        mvc.perform(get("/api/lancamentos/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
    }

    @Test
    @DisplayName("RF-06: saldo evolui ao longo de várias operações")
    void deveEvoluirSaldo_aoLongoDeVariasOperacoes() throws Exception {
        esperarSaldo("0");

        criar("Salário", "1000.00", "ENTRADA", "SALARIO", HOJE);
        esperarSaldo("1000.00");

        long saida = criar("Aluguel", "400.00", "SAIDA", "MORADIA", HOJE);
        esperarSaldo("600.00");

        editar(saida, corpo("Aluguel", "250.00", "SAIDA", "MORADIA", HOJE)).andExpect(status().isOk());
        esperarSaldo("750.00");

        mvc.perform(delete("/api/lancamentos/" + saida)).andExpect(status().isNoContent());
        esperarSaldo("1000.00");
    }

    @Test
    @DisplayName("RN-04: saída de 100.00 após entrada de 100.00 é aceita e saída de 0.01 é recusada")
    void deveAceitarSaidaQueZeraSaldo_eRecusarSaidaDeUmCentavoAMais() throws Exception {
        criar("Entrada", "100.00", "ENTRADA", "OUTROS", HOJE);
        criar("Saída total", "100.00", "SAIDA", "OUTROS", HOJE);

        enviar(corpo("Um centavo", "0.01", "SAIDA", "OUTROS", HOJE))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));

        esperarSaldo("0");
    }

    @Test
    @DisplayName("RN-04: excluir entrada que sustenta saídas é recusado")
    void deveRecusarExclusao_quandoEntradaSustentaSaidas() throws Exception {
        long entrada = criar("Entrada", "100.00", "ENTRADA", "OUTROS", HOJE);
        criar("Saída", "60.00", "SAIDA", "OUTROS", HOJE);

        mvc.perform(delete("/api/lancamentos/" + entrada))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));
    }

    @Test
    @DisplayName("RN-05: lançamento de 30 dias é editável e o de 31 dias é fechado (Clock fixo)")
    void deveRespeitarJanelaDeEdicao_nosLimitesDe30e31Dias() throws Exception {
        long aberto = criar("Trinta dias", "100.00", "ENTRADA", "OUTROS", HOJE.minusDays(30));
        long fechado = criar("Trinta e um", "100.00", "ENTRADA", "OUTROS", HOJE.minusDays(31));

        editar(aberto, corpo("Trinta dias", "120.00", "ENTRADA", "OUTROS", HOJE.minusDays(30)))
                .andExpect(status().isOk());

        editar(fechado, corpo("Trinta e um", "120.00", "ENTRADA", "OUTROS", HOJE.minusDays(31)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("LANCAMENTO_FECHADO"));

        mvc.perform(delete("/api/lancamentos/" + fechado))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("LANCAMENTO_FECHADO"));
    }

    @Test
    @DisplayName("RF-02/RN-07: paginação sobre massa de dados, última página parcial e ordem por data decrescente")
    void devePaginarListagem_comOrdenacaoPorDataDecrescente() throws Exception {
        for (int i = 0; i < 12; i++) {
            criar("Receita " + i, "10.00", "ENTRADA", "VENDAS", HOJE.minusDays(i));
        }

        mvc.perform(get("/api/lancamentos?page=0&size=5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(12))
                .andExpect(jsonPath("$.totalPaginas").value(3))
                .andExpect(jsonPath("$.conteudo.length()").value(5))
                .andExpect(jsonPath("$.conteudo[0].data").value(HOJE.toString()));

        mvc.perform(get("/api/lancamentos?page=2&size=5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo.length()").value(2))
                .andExpect(jsonPath("$.conteudo[1].data").value(HOJE.minusDays(11).toString()));
    }

    @Test
    @DisplayName("RF-02: filtros por tipo, categoria e período (extremos inclusivos) sobre massa de dados")
    void deveFiltrarListagem_porTipoCategoriaEPeriodo() throws Exception {
        criar("Venda antiga", "50.00", "ENTRADA", "VENDAS", HOJE.minusDays(10));
        criar("Venda recente", "50.00", "ENTRADA", "VENDAS", HOJE.minusDays(2));
        criar("Mercado", "20.00", "SAIDA", "ALIMENTACAO", HOJE.minusDays(2));

        mvc.perform(get("/api/lancamentos?tipo=SAIDA"))
                .andExpect(jsonPath("$.totalElementos").value(1));

        mvc.perform(get("/api/lancamentos?categoria=VENDAS"))
                .andExpect(jsonPath("$.totalElementos").value(2));

        mvc.perform(get("/api/lancamentos?dataInicio=" + HOJE.minusDays(10) + "&dataFim=" + HOJE.minusDays(2)))
                .andExpect(jsonPath("$.totalElementos").value(3));

        mvc.perform(get("/api/lancamentos?tipo=ENTRADA&dataInicio=" + HOJE.minusDays(5)))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.conteudo[0].descricao").value("Venda recente"));
    }

    @Test
    @DisplayName("RF-06/RN-06: resumo por período lista só categorias com movimento, em ordem alfabética")
    void deveResumirPorPeriodo_comCategoriasEmOrdemAlfabetica() throws Exception {
        criar("Salário", "3500.00", "ENTRADA", "SALARIO", HOJE);
        criar("Aluguel", "1200.50", "SAIDA", "MORADIA", HOJE);
        criar("Antigo", "10.00", "ENTRADA", "LAZER", HOJE.minusDays(20));

        mvc.perform(get("/api/lancamentos/resumo?dataInicio=" + HOJE.minusDays(5) + "&dataFim=" + HOJE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEntradas").value(3500.00))
                .andExpect(jsonPath("$.totalSaidas").value(1200.50))
                .andExpect(jsonPath("$.saldo").value(2299.50))
                .andExpect(jsonPath("$.porCategoria.length()").value(2))
                .andExpect(jsonPath("$.porCategoria[0].categoria").value("MORADIA"))
                .andExpect(jsonPath("$.porCategoria[1].categoria").value("SALARIO"));
    }

    @Test
    @DisplayName("RN-03: data futura é recusada com 400 e nada é gravado")
    void deveRecusarDataFutura_semGravar() throws Exception {
        enviar(corpo("Futuro", "10.00", "ENTRADA", "OUTROS", HOJE.plusDays(1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACAO"));

        mvc.perform(get("/api/lancamentos"))
                .andExpect(jsonPath("$.totalElementos").value(0));
    }

    @Test
    @DisplayName("Apoio E2E: /api/test/reset não existe no perfil padrão (404)")
    void deveResponder404_noResetDoPerfilPadrao() throws Exception {
        mvc.perform(post("/api/test/reset")).andExpect(status().isNotFound());
    }
}
