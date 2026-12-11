package br.edu.ads.fluxocaixa;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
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
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import br.edu.ads.fluxocaixa.domain.TipoLancamento;
import br.edu.ads.fluxocaixa.repository.LancamentoRepository;

@SpringBootTest
@AutoConfigureMockMvc
class ApplicationIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired LancamentoRepository repository;
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 7);
    private static final String JSON = "{\"descricao\":\"%s\",\"valor\":%s,\"tipo\":\"%s\",\"categoria\":\"%s\",\"data\":\"%s\"}";
    @TestConfiguration static class RelogioFixo {
        @Bean @Primary Clock fixedTestClock() { return Clock.fixed(Instant.parse("2026-12-07T12:00:00Z"), ZoneId.of("America/Sao_Paulo")); }
    }
    @BeforeEach void limpar() { repository.deleteAll(); }
    private String body(String d,String v,String t,String c,LocalDate data) { return JSON.formatted(d,v,t,c,data); }
    private long criar(String d,String v,String t,String c,LocalDate data) throws Exception {
        var result=mvc.perform(post("/api/lancamentos").contentType(MediaType.APPLICATION_JSON).content(body(d,v,t,c,data))).andExpect(status().isCreated()).andReturn();
        return Long.parseLong(result.getResponse().getHeader("Location").replace("/api/lancamentos/", ""));
    }

    @Test void fluxoCompletoCriaConsultaEditaEExclui() throws Exception {
        long id=criar("Entrada","100.00","ENTRADA","SALARIO",HOJE);
        mvc.perform(get("/api/lancamentos/{id}",id)).andExpect(status().isOk()).andExpect(jsonPath("$.valor").value(100));
        mvc.perform(put("/api/lancamentos/{id}",id).contentType(MediaType.APPLICATION_JSON).content(body("Atualizada","120.00","ENTRADA","SALARIO",HOJE))).andExpect(status().isOk()).andExpect(jsonPath("$.descricao").value("Atualizada"));
        mvc.perform(delete("/api/lancamentos/{id}",id)).andExpect(status().isNoContent());
        assertThat(repository.count()).isZero();
    }
    @Test void saldoEvoluiEmOperacoesSucessivas() throws Exception {
        criar("Entrada","150.00","ENTRADA","SALARIO",HOJE); criar("Saída","40.00","SAIDA","MORADIA",HOJE);
        mvc.perform(get("/api/lancamentos/resumo")).andExpect(status().isOk()).andExpect(jsonPath("$.saldo").value(110)).andExpect(jsonPath("$.totalEntradas").value(150)).andExpect(jsonPath("$.totalSaidas").value(40));
    }
    @Test void permiteSaidaQueZeraSaldo() throws Exception { criar("Entrada","100.00","ENTRADA","SALARIO",HOJE); criar("Saída","100.00","SAIDA","MORADIA",HOJE); assertThat(repository.count()).isEqualTo(2); }
    @Test void recusaSaidaQueDeixaSaldoNegativo() throws Exception {
        criar("Entrada","100.00","ENTRADA","SALARIO",HOJE);
        mvc.perform(post("/api/lancamentos").contentType(MediaType.APPLICATION_JSON).content(body("Saída","100.01","SAIDA","MORADIA",HOJE))).andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));
        assertThat(repository.count()).isEqualTo(1);
    }
    @Test void recusaLancamentoComDataFutura() throws Exception {
        mvc.perform(post("/api/lancamentos").contentType(MediaType.APPLICATION_JSON).content(body("Futuro","1.00","ENTRADA","OUTROS",HOJE.plusDays(1)))).andExpect(status().isBadRequest()).andExpect(jsonPath("$.codigo").value("VALIDACAO"));
    }
    @Test void recusaEdicaoForaDaJanelaDeTrintaDias() throws Exception {
        long id=criar("Antigo","20.00","ENTRADA","SALARIO",HOJE.minusDays(31));
        mvc.perform(put("/api/lancamentos/{id}",id).contentType(MediaType.APPLICATION_JSON).content(body("Editado","20.00","ENTRADA","SALARIO",HOJE))).andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.codigo").value("LANCAMENTO_FECHADO"));
    }
    @Test void filtrosCombinadosEPeriodoInclusivo() throws Exception {
        criar("Dentro","10.00","ENTRADA","SALARIO",HOJE.minusDays(1)); criar("Outro tipo","5.00","SAIDA","SALARIO",HOJE); criar("Outra categoria","4.00","ENTRADA","VENDAS",HOJE);
        mvc.perform(get("/api/lancamentos?tipo=ENTRADA&categoria=SALARIO&dataInicio="+HOJE.minusDays(1)+"&dataFim="+HOJE)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(1)).andExpect(jsonPath("$.conteudo[0].descricao").value("Dentro"));
    }
    @Test void paginaResultadosEOrdenacaoDeterministica() throws Exception {
        criar("Item Um","1.00","ENTRADA","OUTROS",HOJE); criar("Item Dois","1.00","ENTRADA","OUTROS",HOJE); criar("Item Três","1.00","ENTRADA","OUTROS",HOJE);
        mvc.perform(get("/api/lancamentos?page=1&size=2")).andExpect(status().isOk()).andExpect(jsonPath("$.conteudo.length()").value(1)).andExpect(jsonPath("$.pagina").value(1)).andExpect(jsonPath("$.totalPaginas").value(2));
    }
    @Test void resumoAgrupaPorCategoriaETipo() throws Exception {
        criar("Entrada A","10.00","ENTRADA","SALARIO",HOJE); criar("Saída B","3.00","SAIDA","SALARIO",HOJE);
        mvc.perform(get("/api/lancamentos/resumo")).andExpect(status().isOk()).andExpect(jsonPath("$.porCategoria.length()").value(1)).andExpect(jsonPath("$.porCategoria[0].totalEntradas").value(10)).andExpect(jsonPath("$.porCategoria[0].totalSaidas").value(3));
    }
    @Test void endpointDeResetNaoExisteNoPerfilPadrao() throws Exception { mvc.perform(post("/api/test/reset")).andExpect(status().isNotFound()).andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO")); }
}
