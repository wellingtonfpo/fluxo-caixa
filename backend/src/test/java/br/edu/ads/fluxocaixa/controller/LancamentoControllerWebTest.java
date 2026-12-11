package br.edu.ads.fluxocaixa.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.Lancamento;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;
import br.edu.ads.fluxocaixa.dto.FiltroLancamentos;
import br.edu.ads.fluxocaixa.dto.ResumoResponse;
import br.edu.ads.fluxocaixa.exception.LancamentoNaoEncontradoException;
import br.edu.ads.fluxocaixa.exception.SaldoInsuficienteException;
import br.edu.ads.fluxocaixa.service.LancamentoService;

@WebMvcTest(LancamentoController.class)
class LancamentoControllerWebTest {
    @Autowired MockMvc mvc;
    @MockBean LancamentoService service;
    private static final String BODY = """
            {"descricao":"Salário","valor":100.00,"tipo":"ENTRADA","categoria":"SALARIO","data":"2026-12-01"}
            """;
    private Lancamento lancamento() { return new Lancamento("Salário", new BigDecimal("100.00"), TipoLancamento.ENTRADA, Categoria.SALARIO, LocalDate.of(2026,12,1), Instant.parse("2026-12-01T12:00:00Z")); }

    @Test void criarRetorna201LocationEJson() throws Exception {
        when(service.criar(any())).thenAnswer(i -> { var l=lancamento(); var f=Lancamento.class.getDeclaredField("id"); f.setAccessible(true); f.set(l, 12L); return l; });
        mvc.perform(post("/api/lancamentos").contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isCreated()).andExpect(header().string("Location","/api/lancamentos/12")).andExpect(jsonPath("$.descricao").value("Salário")).andExpect(jsonPath("$.valor").value(100.0));
    }
    @Test void listarRetornaPagina() throws Exception {
        when(service.listar(any(), any(), any())).thenReturn(new PageImpl<>(List.of(lancamento()), PageRequest.of(0,10),1));
        mvc.perform(get("/api/lancamentos")).andExpect(status().isOk()).andExpect(jsonPath("$.conteudo[0].tipo").value("ENTRADA")).andExpect(jsonPath("$.totalElementos").value(1));
    }
    @Test void buscarRetornaLancamento() throws Exception { when(service.buscar(1L)).thenReturn(lancamento()); mvc.perform(get("/api/lancamentos/1")).andExpect(status().isOk()).andExpect(jsonPath("$.categoria").value("SALARIO")); }
    @Test void buscarAusenteRetorna404Traduzido() throws Exception { when(service.buscar(99L)).thenThrow(new LancamentoNaoEncontradoException(99L)); mvc.perform(get("/api/lancamentos/99")).andExpect(status().isNotFound()).andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO")); }
    @Test void atualizarRetornaJsonAtualizado() throws Exception { when(service.atualizar(anyLong(),any())).thenReturn(lancamento()); mvc.perform(put("/api/lancamentos/1").contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isOk()).andExpect(jsonPath("$.descricao").value("Salário")); }
    @Test void excluirRetorna204SemCorpo() throws Exception { mvc.perform(delete("/api/lancamentos/1")).andExpect(status().isNoContent()).andExpect(content().string("")); }
    @Test void resumoRetornaTotais() throws Exception { when(service.resumo(any(),any())).thenReturn(new ResumoResponse(new BigDecimal("100.00"),BigDecimal.ZERO,new BigDecimal("100.00"),List.of())); mvc.perform(get("/api/lancamentos/resumo")).andExpect(status().isOk()).andExpect(jsonPath("$.saldo").value(100.0)); }
    @Test void rejeitaDescricaoCurta() throws Exception { mvc.perform(post("/api/lancamentos").contentType(MediaType.APPLICATION_JSON).content(BODY.replace("Salário","ab"))).andExpect(status().isBadRequest()).andExpect(jsonPath("$.codigo").value("VALIDACAO")).andExpect(jsonPath("$.erros[0].campo").value("descricao")); }
    @Test void rejeitaValorZero() throws Exception { mvc.perform(post("/api/lancamentos").contentType(MediaType.APPLICATION_JSON).content(BODY.replace("100.00","0"))).andExpect(status().isBadRequest()).andExpect(jsonPath("$.erros[0].campo").value("valor")); }
    @Test void rejeitaValorComTresCasas() throws Exception { mvc.perform(post("/api/lancamentos").contentType(MediaType.APPLICATION_JSON).content(BODY.replace("100.00","1.234"))).andExpect(status().isBadRequest()).andExpect(jsonPath("$.codigo").value("VALIDACAO")); }
    @Test void rejeitaCamposNulos() throws Exception { mvc.perform(post("/api/lancamentos").contentType(MediaType.APPLICATION_JSON).content("{}" )).andExpect(status().isBadRequest()).andExpect(jsonPath("$.erros.length()").value(5)); }
    @Test void jsonMalformadoTemErroPadronizado() throws Exception { mvc.perform(post("/api/lancamentos").contentType(MediaType.APPLICATION_JSON).content("{" )).andExpect(status().isBadRequest()).andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA")); }
    @Test void enumInvalidoTemErroPadronizado() throws Exception { mvc.perform(post("/api/lancamentos").contentType(MediaType.APPLICATION_JSON).content(BODY.replace("ENTRADA","CREDITO"))).andExpect(status().isBadRequest()).andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA")); }
    @Test void tipoDeMidiaIncorretoRetorna415() throws Exception { mvc.perform(post("/api/lancamentos").contentType(MediaType.TEXT_PLAIN).content(BODY)).andExpect(status().isUnsupportedMediaType()).andExpect(jsonPath("$.codigo").value("MIDIA_NAO_SUPORTADA")); }
    @Test void tamanhoMaiorQueLimiteRetorna400() throws Exception { when(service.listar(any(),any(),any())).thenThrow(new br.edu.ads.fluxocaixa.exception.RequisicaoInvalidaException("size inválido")); mvc.perform(get("/api/lancamentos?size=51")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA")); }
}
