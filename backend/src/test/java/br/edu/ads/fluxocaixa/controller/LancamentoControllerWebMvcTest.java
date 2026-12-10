package br.edu.ads.fluxocaixa.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.Lancamento;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;
import br.edu.ads.fluxocaixa.dto.LancamentoRequest;
import br.edu.ads.fluxocaixa.dto.ResumoResponse;
import br.edu.ads.fluxocaixa.exception.DadosInvalidosException;
import br.edu.ads.fluxocaixa.exception.LancamentoFechadoException;
import br.edu.ads.fluxocaixa.exception.LancamentoNaoEncontradoException;
import br.edu.ads.fluxocaixa.exception.RequisicaoInvalidaException;
import br.edu.ads.fluxocaixa.exception.SaldoInsuficienteException;
import br.edu.ads.fluxocaixa.service.LancamentoService;

@WebMvcTest(LancamentoController.class)
class LancamentoControllerWebMvcTest {

    private static final String HOJE = "2026-12-06";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private LancamentoService service;

    private Lancamento lancamento(Long id, String descricao, String valor,
            TipoLancamento tipo, Categoria categoria, String data) {
        Lancamento lancamento = new Lancamento(descricao, new BigDecimal(valor), tipo, categoria,
                LocalDate.parse(data), java.time.Instant.parse("2026-12-06T15:00:00Z"));
        org.springframework.test.util.ReflectionTestUtils.setField(lancamento, "id", id);
        return lancamento;
    }

    private String requisicaoEntrada() {
        return """
                {"descricao":"Salario","valor":100.00,"tipo":"ENTRADA","categoria":"SALARIO","data":"%s"}
                """.formatted(HOJE);
    }

    @Test
    void postDeveRetornar201ComLocationECorpo() throws Exception {
        Lancamento criado = lancamento(42L, "Salario", "100.00", TipoLancamento.ENTRADA,
                Categoria.SALARIO, HOJE);
        when(service.criar(any(LancamentoRequest.class))).thenReturn(criado);

        mvc.perform(post("/api/lancamentos").contentType("application/json").content(requisicaoEntrada()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/lancamentos/42"))
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.descricao").value("Salario"))
                .andExpect(jsonPath("$.valor").value(100.00))
                .andExpect(jsonPath("$.tipo").value("ENTRADA"));
    }

    @Test
    void postComBeanValidationDeveRetornar400Validacao() throws Exception {
        mvc.perform(post("/api/lancamentos").contentType("application/json")
                        .content("""
                                {"descricao":"","valor":0,"tipo":null,"categoria":null,"data":null}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACAO"))
                .andExpect(jsonPath("$.erros").isArray());
    }

    @Test
    void postDadosInvalidosDeveRetornar400ValidacaoComErros() throws Exception {
        when(service.criar(any(LancamentoRequest.class)))
                .thenThrow(new DadosInvalidosException("data", "não pode ser futura"));

        mvc.perform(post("/api/lancamentos").contentType("application/json").content(requisicaoEntrada()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACAO"))
                .andExpect(jsonPath("$.erros[0].campo").value("data"));
    }

    @Test
    void postSaldoInsuficienteDeveRetornar422() throws Exception {
        when(service.criar(any(LancamentoRequest.class))).thenThrow(new SaldoInsuficienteException());

        mvc.perform(post("/api/lancamentos").contentType("application/json").content(requisicaoEntrada()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));
    }

    @Test
    void postJsonMalformadoDeveRetornar400() throws Exception {
        mvc.perform(post("/api/lancamentos").contentType("application/json").content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA"));
    }

    @Test
    void postEnumInvalidoDeveRetornar400() throws Exception {
        mvc.perform(post("/api/lancamentos").contentType("application/json")
                        .content("""
                                {"descricao":"Teste","valor":10,"tipo":"INVALIDO","categoria":"SALARIO","data":"2026-12-06"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA"));
    }

    @Test
    void postSemJsonDeveRetornar415() throws Exception {
        mvc.perform(post("/api/lancamentos").content(requisicaoEntrada()))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.codigo").value("MIDIA_NAO_SUPORTADA"));
    }

    @Test
    void getListarDeveRetornar200ComEstruturaDaPagina() throws Exception {
        Lancamento lancamento = lancamento(1L, "Salario", "100.00", TipoLancamento.ENTRADA,
                Categoria.SALARIO, HOJE);
        when(service.listar(any(), eq(null), eq(10)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(lancamento),
                        PageRequest.of(0, 10), 1));

        mvc.perform(get("/api/lancamentos").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.tamanho").value(10))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.conteudo[0].id").value(1));
    }

    @Test
    void getListarDeveRepassarTodosOsParametros() throws Exception {
        when(service.listar(any(), eq(2), eq(5)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(2, 5), 0));

        mvc.perform(get("/api/lancamentos")
                        .param("tipo", "ENTRADA")
                        .param("categoria", "SALARIO")
                        .param("dataInicio", "2026-01-01")
                        .param("dataFim", "2026-12-31")
                        .param("page", "2")
                        .param("size", "5"))
                .andExpect(status().isOk());

        verify(service).listar(any(), eq(2), eq(5));
    }

    @Test
    void getListarComParametroInvalidoDeveRetornar400() throws Exception {
        when(service.listar(any(), eq(null), eq(51)))
                .thenThrow(new RequisicaoInvalidaException("O parâmetro size deve estar entre 1 e 50."));

        mvc.perform(get("/api/lancamentos").param("size", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA"));
    }

    @Test
    void getBuscarDeveRetornar200() throws Exception {
        when(service.buscar(7L)).thenReturn(lancamento(7L, "Mercado", "50.00",
                TipoLancamento.SAIDA, Categoria.ALIMENTACAO, HOJE));

        mvc.perform(get("/api/lancamentos/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.descricao").value("Mercado"));
    }

    @Test
    void getBuscarInexistenteDeveRetornar404() throws Exception {
        when(service.buscar(99L)).thenThrow(new LancamentoNaoEncontradoException(99L));

        mvc.perform(get("/api/lancamentos/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
    }

    @Test
    void putDeveRetornar200() throws Exception {
        Lancamento atualizado = lancamento(7L, "Novo nome", "80.00",
                TipoLancamento.ENTRADA, Categoria.SALARIO, HOJE);
        when(service.atualizar(eq(7L), any(LancamentoRequest.class))).thenReturn(atualizado);

        mvc.perform(put("/api/lancamentos/7").contentType("application/json").content(requisicaoEntrada()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.descricao").value("Novo nome"));
    }

    @Test
    void putLancamentoFechadoDeveRetornar422() throws Exception {
        when(service.atualizar(eq(7L), any(LancamentoRequest.class)))
                .thenThrow(new LancamentoFechadoException(30));

        mvc.perform(put("/api/lancamentos/7").contentType("application/json").content(requisicaoEntrada()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("LANCAMENTO_FECHADO"));
    }

    @Test
    void putNaoEncontradoDeveRetornar404() throws Exception {
        when(service.atualizar(eq(99L), any(LancamentoRequest.class)))
                .thenThrow(new LancamentoNaoEncontradoException(99L));

        mvc.perform(put("/api/lancamentos/99").contentType("application/json").content(requisicaoEntrada()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
    }

    @Test
    void deleteDeveRetornar204SemCorpo() throws Exception {
        mvc.perform(delete("/api/lancamentos/7"))
                .andExpect(status().isNoContent())
                .andExpect(jsonPath("$").doesNotExist());
    }

    @Test
    void deleteLancamentoFechadoDeveRetornar422() throws Exception {
        doThrow(new LancamentoFechadoException(30)).when(service).excluir(7L);

        mvc.perform(delete("/api/lancamentos/7"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("LANCAMENTO_FECHADO"));
    }

    @Test
    void resumoDeveRetornar200ComTotaisEPorCategoria() throws Exception {
        ResumoResponse resposta = new ResumoResponse(new BigDecimal("100.00"), new BigDecimal("40.00"),
                new BigDecimal("60.00"),
                List.of(new ResumoResponse.TotalCategoria(Categoria.SALARIO,
                        new BigDecimal("100.00"), BigDecimal.ZERO)));
        when(service.resumo(LocalDate.parse("2026-01-01"), LocalDate.parse("2026-12-31")))
                .thenReturn(resposta);

        mvc.perform(get("/api/lancamentos/resumo")
                        .param("dataInicio", "2026-01-01")
                        .param("dataFim", "2026-12-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEntradas").value(100.00))
                .andExpect(jsonPath("$.saldo").value(60.00))
                .andExpect(jsonPath("$.porCategoria[0].categoria").value("SALARIO"));
    }

    @Test
    void resumoComPeriodoInvalidoDeveRetornar400() throws Exception {
        when(service.resumo(LocalDate.parse("2026-12-31"), LocalDate.parse("2026-01-01")))
                .thenThrow(new RequisicaoInvalidaException("dataInicio não pode ser posterior a dataFim."));

        mvc.perform(get("/api/lancamentos/resumo")
                        .param("dataInicio", "2026-12-31")
                        .param("dataFim", "2026-01-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA"));
    }

    @Test
    void rotaInexistenteMetodoInvalidoEErroInternoDevemUsarContrato() throws Exception {
        mvc.perform(get("/api/rota-inexistente"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));

        mvc.perform(post("/api/lancamentos/7"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.codigo").value("METODO_NAO_PERMITIDO"));
    }

    @Test
    void erroInternoNaoDeveVazarMensagemOuStackTrace() throws Exception {
        when(service.buscar(1L)).thenThrow(new RuntimeException("senha-secreta"));

        mvc.perform(get("/api/lancamentos/1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.codigo").value("ERRO_INTERNO"))
                .andExpect(jsonPath("$.mensagem").value("Erro interno. Tente novamente mais tarde."));
    }
}