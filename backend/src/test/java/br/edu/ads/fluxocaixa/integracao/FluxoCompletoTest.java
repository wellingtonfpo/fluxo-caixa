package br.edu.ads.fluxocaixa.integracao;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import br.edu.ads.fluxocaixa.repository.LancamentoRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(FluxoCompletoTest.RelogioFixoConfig.class)
class FluxoCompletoTest {

    static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    static final LocalDate HOJE = LocalDate.of(2026, 12, 9);

    @TestConfiguration
    static class RelogioFixoConfig {
        @Bean
        @Primary
        Clock relogioFixo() {
            return Clock.fixed(HOJE.atTime(12, 0).atZone(FUSO).toInstant(), FUSO);
        }
    }

    @Autowired
    MockMvc mockMvc;

    @Autowired
    LancamentoRepository repository;

    @BeforeEach
    void limparBanco() {
        repository.deleteAll();
    }

    private String json(String descricao, String valor, String tipo, String categoria, LocalDate data) {
        return """
               {"descricao":"%s","valor":%s,"tipo":"%s","categoria":"%s","data":"%s"}"""
               .formatted(descricao, valor, tipo, categoria, data);
    }

    private ResultActions postar(String descricao, String valor, String tipo, String categoria, LocalDate data)
            throws Exception {
        return mockMvc.perform(post("/api/lancamentos")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(descricao, valor, tipo, categoria, data)));
    }

    private long criar(String descricao, String valor, String tipo, String categoria, LocalDate data)
            throws Exception {
        String resposta = postar(descricao, valor, tipo, categoria, data)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.parse(resposta).read("$.id", Long.class);
    }

    private ResultActions editar(long id, String descricao, String valor, String tipo, String categoria,
                                 LocalDate data) throws Exception {
        return mockMvc.perform(put("/api/lancamentos/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(descricao, valor, tipo, categoria, data)));
    }

    @Test
    @DisplayName("RF-01 a RF-05: criar, consultar, editar, excluir e consultar de novo")
    void deveCumprirOCicloCompletoDeUmLancamento() throws Exception {
        long id = criar("Salário de dezembro", "3500.00", "ENTRADA", "SALARIO", HOJE.minusDays(4));

        mockMvc.perform(get("/api/lancamentos/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value((int) id))
                .andExpect(jsonPath("$.descricao").value("Salário de dezembro"))
                .andExpect(jsonPath("$.valor").value(3500.0));

        editar(id, "Salário corrigido", "4000.00", "ENTRADA", "SALARIO", HOJE.minusDays(3))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value((int) id))
                .andExpect(jsonPath("$.descricao").value("Salário corrigido"))
                .andExpect(jsonPath("$.valor").value(4000.0))
                .andExpect(jsonPath("$.data").value(HOJE.minusDays(3).toString()));

        mockMvc.perform(delete("/api/lancamentos/" + id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/lancamentos/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
    }

    @Test
    @DisplayName("RF-06: o saldo do resumo evolui a cada lançamento criado e editado")
    void deveAtualizarOSaldoConformeOsLancamentos() throws Exception {
        criar("Salário", "1000.00", "ENTRADA", "SALARIO", HOJE.minusDays(5));
        long aluguel = criar("Aluguel", "300.00", "SAIDA", "MORADIA", HOJE.minusDays(4));
        criar("Mercado", "200.50", "SAIDA", "ALIMENTACAO", HOJE.minusDays(3));

        mockMvc.perform(get("/api/lancamentos/resumo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEntradas").value(1000.0))
                .andExpect(jsonPath("$.totalSaidas").value(500.5))
                .andExpect(jsonPath("$.saldo").value(499.5));

        editar(aluguel, "Aluguel", "100.00", "SAIDA", "MORADIA", HOJE.minusDays(4))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/lancamentos/resumo"))
                .andExpect(jsonPath("$.saldo").value(699.5));
    }

    @Test
    @DisplayName("RN-04: saída que zera o saldo é aceita e a que o deixaria negativo é recusada")
    void deveRecusarSaidaQueDeixariaSaldoNegativo() throws Exception {
        criar("Entrada", "100.00", "ENTRADA", "SALARIO", HOJE.minusDays(2));
        criar("Saída total", "100.00", "SAIDA", "MORADIA", HOJE.minusDays(1));

        postar("Saída extra", "0.01", "SAIDA", "LAZER", HOJE)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));

        mockMvc.perform(get("/api/lancamentos/resumo"))
                .andExpect(jsonPath("$.saldo").value(0.0));
    }

    @Test
    @DisplayName("RN-04: excluir a entrada que sustenta as saídas devolve 422 SALDO_INSUFICIENTE")
    void deveRecusarExclusaoQueDeixariaSaldoNegativo() throws Exception {
        long entrada = criar("Entrada", "100.00", "ENTRADA", "SALARIO", HOJE.minusDays(2));
        criar("Saída", "100.00", "SAIDA", "MORADIA", HOJE.minusDays(1));

        mockMvc.perform(delete("/api/lancamentos/" + entrada))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));

        mockMvc.perform(get("/api/lancamentos/" + entrada))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("RN-05: com 31 dias o lançamento está fechado; com 30 dias ainda pode ser excluído")
    void deveFecharLancamentoAPartirDe31Dias() throws Exception {
        long fechado = criar("Entrada antiga", "100.00", "ENTRADA", "SALARIO", HOJE.minusDays(31));

        editar(fechado, "Entrada antiga", "100.00", "ENTRADA", "SALARIO", HOJE.minusDays(31))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("LANCAMENTO_FECHADO"));
        mockMvc.perform(delete("/api/lancamentos/" + fechado))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("LANCAMENTO_FECHADO"));

        long noLimite = criar("Entrada no limite", "100.00", "ENTRADA", "SALARIO", HOJE.minusDays(30));
        mockMvc.perform(delete("/api/lancamentos/" + noLimite))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("RN-03: data de amanhã é recusada com 400 VALIDACAO e a de hoje é aceita")
    void deveRecusarDataFutura_eAceitarHoje() throws Exception {
        postar("Lançamento futuro", "10.00", "ENTRADA", "SALARIO", HOJE.plusDays(1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACAO"))
                .andExpect(jsonPath("$.erros[0].campo").value("data"));

        postar("Lançamento de hoje", "10.00", "ENTRADA", "SALARIO", HOJE)
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("RF-02: filtros de tipo e período combinados sobre uma massa de lançamentos")
    void deveFiltrarListagemPorTipoEPeriodo() throws Exception {
        criar("Salário", "1000.00", "ENTRADA", "SALARIO", HOJE.minusDays(20));
        criar("Venda A", "500.00", "ENTRADA", "VENDAS", HOJE.minusDays(10));
        criar("Aluguel", "300.00", "SAIDA", "MORADIA", HOJE.minusDays(15));
        criar("Mercado", "120.00", "SAIDA", "ALIMENTACAO", HOJE.minusDays(8));
        criar("Cinema", "50.00", "SAIDA", "LAZER", HOJE.minusDays(3));
        criar("Ônibus", "20.00", "SAIDA", "TRANSPORTE", HOJE.minusDays(1));

        mockMvc.perform(get("/api/lancamentos")
                        .param("tipo", "SAIDA")
                        .param("dataInicio", HOJE.minusDays(10).toString())
                        .param("dataFim", HOJE.minusDays(3).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(2))
                .andExpect(jsonPath("$.conteudo", hasSize(2)))
                .andExpect(jsonPath("$.conteudo[0].descricao").value("Cinema"))
                .andExpect(jsonPath("$.conteudo[1].descricao").value("Mercado"));
    }

    @Test
    @DisplayName("RN-07: paginação com 12 lançamentos e ordenação por data decrescente")
    void devePaginarEOrdenarPorDataDecrescente() throws Exception {
        for (int i = 0; i < 12; i++) {
            criar("Lançamento %02d".formatted(i), "10.00", "ENTRADA", "SALARIO", HOJE.minusDays(i));
        }

        mockMvc.perform(get("/api/lancamentos"))
                .andExpect(jsonPath("$.tamanho").value(10))
                .andExpect(jsonPath("$.conteudo", hasSize(10)))
                .andExpect(jsonPath("$.conteudo[0].descricao").value("Lançamento 00"));

        mockMvc.perform(get("/api/lancamentos").param("page", "1").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(1))
                .andExpect(jsonPath("$.conteudo", hasSize(5)))
                .andExpect(jsonPath("$.totalElementos").value(12))
                .andExpect(jsonPath("$.totalPaginas").value(3))
                .andExpect(jsonPath("$.conteudo[0].descricao").value("Lançamento 05"));

        mockMvc.perform(get("/api/lancamentos").param("page", "2").param("size", "5"))
                .andExpect(jsonPath("$.conteudo", hasSize(2)));
    }

    @Test
    @DisplayName("RN-06: resumo traz só categorias com movimento, em ordem alfabética, e ignora o tipo da URL")
    void deveResumirPorCategoriaEmOrdemAlfabetica() throws Exception {
        criar("Salário", "1000.00", "ENTRADA", "SALARIO", HOJE.minusDays(6));
        criar("Venda", "100.00", "ENTRADA", "VENDAS", HOJE.minusDays(5));
        criar("Aluguel", "200.00", "SAIDA", "MORADIA", HOJE.minusDays(4));
        criar("Mercado", "50.00", "SAIDA", "ALIMENTACAO", HOJE.minusDays(3));

        mockMvc.perform(get("/api/lancamentos/resumo").param("tipo", "SAIDA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEntradas").value(1100.0))
                .andExpect(jsonPath("$.totalSaidas").value(250.0))
                .andExpect(jsonPath("$.saldo").value(850.0))
                .andExpect(jsonPath("$.porCategoria", hasSize(4)))
                .andExpect(jsonPath("$.porCategoria[0].categoria").value("ALIMENTACAO"))
                .andExpect(jsonPath("$.porCategoria[0].totalSaidas").value(50.0))
                .andExpect(jsonPath("$.porCategoria[1].categoria").value("MORADIA"))
                .andExpect(jsonPath("$.porCategoria[2].categoria").value("SALARIO"))
                .andExpect(jsonPath("$.porCategoria[2].totalEntradas").value(1000.0))
                .andExpect(jsonPath("$.porCategoria[3].categoria").value("VENDAS"))
                .andExpect(jsonPath("$.porCategoria[*].categoria", not(hasItem("LAZER"))));
    }

    @Test
    @DisplayName("Ordem das verificações: PUT de lançamento fechado com data futura devolve 422, não 400")
    void deveVerificarJanelaAntesDaData_noPut() throws Exception {
        long fechado = criar("Entrada antiga", "100.00", "ENTRADA", "SALARIO", HOJE.minusDays(31));

        editar(fechado, "Entrada antiga", "100.00", "ENTRADA", "SALARIO", HOJE.plusDays(1))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("LANCAMENTO_FECHADO"));
    }

    @Test
    @DisplayName("RF-04: PUT com corpo inválido em id inexistente devolve 400, porque a validação do corpo vem antes da busca do id")
    void deveDevolver400_quandoPutTemCorpoInvalido_eIdNaoExiste() throws Exception {
        editar(999999L, "ab", "100.00", "ENTRADA", "SALARIO", HOJE)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACAO"));
    }

    @Test
    @DisplayName("RF-04: PUT com corpo válido em id inexistente devolve 404")
    void deveDevolver404_quandoPutTemCorpoValido_eIdNaoExiste() throws Exception {
        editar(999999L, "Mercado", "100.00", "ENTRADA", "SALARIO", HOJE)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
    }

    @Test
    @DisplayName("Apoio E2E: POST /api/test/reset não existe no perfil padrão")
    void deveDevolver404_noResetFora_doPerfilE2e() throws Exception {
        mockMvc.perform(post("/api/test/reset"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
    }
}
