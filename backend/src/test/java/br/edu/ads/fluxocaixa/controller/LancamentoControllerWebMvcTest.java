package br.edu.ads.fluxocaixa.controller;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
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
    @DisplayName("RF-01: POST /api/lancamentos deve retornar 201 com cabeçalho Location e corpo JSON")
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
    @DisplayName("RF-01 / RN-01 / RN-02: POST com Bean Validation inválida deve retornar 400 VALIDACAO")
    void postComBeanValidationDeveRetornar400Validacao() throws Exception {
        mvc.perform(post("/api/lancamentos").contentType("application/json")
                        .content("""
                                {"descricao":"","valor":0,"tipo":null,"categoria":null,"data":null}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACAO"))
                .andExpect(jsonPath("$.erros[*].campo",
                        containsInAnyOrder("categoria", "data", "descricao", "tipo", "valor")));
    }

    @Test
    @DisplayName("RF-01 / RN-03: POST com DadosInvalidosException deve retornar 400 VALIDACAO com erro do campo")
    void postDadosInvalidosDeveRetornar400ValidacaoComErros() throws Exception {
        when(service.criar(any(LancamentoRequest.class)))
                .thenThrow(new DadosInvalidosException("data", "não pode ser futura"));

        mvc.perform(post("/api/lancamentos").contentType("application/json").content(requisicaoEntrada()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACAO"))
                .andExpect(jsonPath("$.erros[0].campo").value("data"));
    }

    @Test
    @DisplayName("RF-01 / RN-04: POST com saldo insuficiente deve retornar 422 SALDO_INSUFICIENTE")
    void postSaldoInsuficienteDeveRetornar422() throws Exception {
        when(service.criar(any(LancamentoRequest.class))).thenThrow(new SaldoInsuficienteException());

        mvc.perform(post("/api/lancamentos").contentType("application/json").content(requisicaoEntrada()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));
    }

    @Test
    @DisplayName("RF-01: POST com JSON malformado deve retornar 400 REQUISICAO_INVALIDA")
    void postJsonMalformadoDeveRetornar400() throws Exception {
        mvc.perform(post("/api/lancamentos").contentType("application/json").content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA"));
    }

    @Test
    @DisplayName("RF-01: POST com enum inválido deve retornar 400 REQUISICAO_INVALIDA")
    void postEnumInvalidoDeveRetornar400() throws Exception {
        mvc.perform(post("/api/lancamentos").contentType("application/json")
                        .content("""
                                {"descricao":"Teste","valor":10,"tipo":"INVALIDO","categoria":"SALARIO","data":"2026-12-06"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA"));
    }

    @Test
    @DisplayName("RF-01: POST sem Content-Type application/json deve retornar 415 MIDIA_NAO_SUPORTADA")
    void postSemJsonDeveRetornar415() throws Exception {
        mvc.perform(post("/api/lancamentos").content(requisicaoEntrada()))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.codigo").value("MIDIA_NAO_SUPORTADA"));
    }

    @Test
    @DisplayName("RF-02: GET /api/lancamentos deve retornar 200 com estrutura de paginação")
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
    @DisplayName("RF-02: GET /api/lancamentos deve repassar filtros, página e tamanho ao serviço")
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
    @DisplayName("RF-02 / RN-07: GET /api/lancamentos com size > 50 deve retornar 400 REQUISICAO_INVALIDA")
    void getListarComParametroInvalidoDeveRetornar400() throws Exception {
        when(service.listar(any(), eq(null), eq(51)))
                .thenThrow(new RequisicaoInvalidaException("O parâmetro size deve estar entre 1 e 50."));

        mvc.perform(get("/api/lancamentos").param("size", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA"));
    }

    @Test
    @DisplayName("RF-03: GET /api/lancamentos/{id} deve retornar 200 com o lançamento")
    void getBuscarDeveRetornar200() throws Exception {
        when(service.buscar(7L)).thenReturn(lancamento(7L, "Mercado", "50.00",
                TipoLancamento.SAIDA, Categoria.ALIMENTACAO, HOJE));

        mvc.perform(get("/api/lancamentos/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.descricao").value("Mercado"));
    }

    @Test
    @DisplayName("RF-03: GET /api/lancamentos/{id} inexistente deve retornar 404 NAO_ENCONTRADO")
    void getBuscarInexistenteDeveRetornar404() throws Exception {
        when(service.buscar(99L)).thenThrow(new LancamentoNaoEncontradoException(99L));

        mvc.perform(get("/api/lancamentos/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
    }

    @Test
    @DisplayName("RF-04: PUT /api/lancamentos/{id} deve retornar 200 com o lançamento atualizado")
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
    @DisplayName("RF-04 / RN-01: PUT com Bean Validation inválida deve retornar 400 VALIDACAO")
    void putComBeanValidationDeveRetornar400Validacao() throws Exception {
        mvc.perform(put("/api/lancamentos/7").contentType("application/json")
                        .content("""
                                {"descricao":"ab","valor":0,"tipo":null,"categoria":null,"data":null}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACAO"))
                .andExpect(jsonPath("$.erros[*].campo",
                        containsInAnyOrder("categoria", "data", "descricao", "tipo", "valor")));
    }

    @Test
    @DisplayName("RF-04 / RN-05: PUT em lançamento fechado deve retornar 422 LANCAMENTO_FECHADO")
    void putLancamentoFechadoDeveRetornar422() throws Exception {
        when(service.atualizar(eq(7L), any(LancamentoRequest.class)))
                .thenThrow(new LancamentoFechadoException(30));

        mvc.perform(put("/api/lancamentos/7").contentType("application/json").content(requisicaoEntrada()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("LANCAMENTO_FECHADO"));
    }

    @Test
    @DisplayName("RF-04 / RN-04: PUT que deixa saldo negativo deve retornar 422 SALDO_INSUFICIENTE")
    void putSaldoInsuficienteDeveRetornar422() throws Exception {
        when(service.atualizar(eq(7L), any(LancamentoRequest.class)))
                .thenThrow(new SaldoInsuficienteException());

        mvc.perform(put("/api/lancamentos/7").contentType("application/json").content(requisicaoEntrada()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));
    }

    @Test
    @DisplayName("RF-04: PUT em id inexistente deve retornar 404 NAO_ENCONTRADO")
    void putNaoEncontradoDeveRetornar404() throws Exception {
        when(service.atualizar(eq(99L), any(LancamentoRequest.class)))
                .thenThrow(new LancamentoNaoEncontradoException(99L));

        mvc.perform(put("/api/lancamentos/99").contentType("application/json").content(requisicaoEntrada()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
    }

    @Test
    @DisplayName("RF-05: DELETE /api/lancamentos/{id} deve retornar 204 sem corpo")
    void deleteDeveRetornar204SemCorpo() throws Exception {
        mvc.perform(delete("/api/lancamentos/7"))
                .andExpect(status().isNoContent())
                .andExpect(jsonPath("$").doesNotExist());
    }

    @Test
    @DisplayName("RF-05: DELETE em id inexistente deve retornar 404 NAO_ENCONTRADO")
    void deleteNaoEncontradoDeveRetornar404() throws Exception {
        doThrow(new LancamentoNaoEncontradoException(99L)).when(service).excluir(99L);

        mvc.perform(delete("/api/lancamentos/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
    }

    @Test
    @DisplayName("RF-05 / RN-05: DELETE em lançamento fechado deve retornar 422 LANCAMENTO_FECHADO")
    void deleteLancamentoFechadoDeveRetornar422() throws Exception {
        doThrow(new LancamentoFechadoException(30)).when(service).excluir(7L);

        mvc.perform(delete("/api/lancamentos/7"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("LANCAMENTO_FECHADO"));
    }

    @Test
    @DisplayName("RF-05 / RN-04: DELETE que deixa saldo negativo deve retornar 422 SALDO_INSUFICIENTE")
    void deleteSaldoInsuficienteDeveRetornar422() throws Exception {
        doThrow(new SaldoInsuficienteException()).when(service).excluir(7L);

        mvc.perform(delete("/api/lancamentos/7"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));
    }

    @Test
    @DisplayName("RF-06 / RN-06: GET /api/lancamentos/resumo deve retornar 200 com totais e porCategoria")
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
    @DisplayName("RF-06: GET /api/lancamentos/resumo com período inválido deve retornar 400 REQUISICAO_INVALIDA")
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
    @DisplayName("Contrato: rota inexistente (404) e método HTTP inválido (405) devem seguir formato de erro")
    void rotaInexistenteMetodoInvalidoEErroInternoDevemUsarContrato() throws Exception {
        mvc.perform(get("/api/rota-inexistente"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));

        mvc.perform(post("/api/lancamentos/7"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.codigo").value("METODO_NAO_PERMITIDO"));
    }

    @Test
    @DisplayName("Contrato: erro inesperado deve retornar 500 ERRO_INTERNO sem vazar detalhes internos")
    void erroInternoNaoDeveVazarMensagemOuStackTrace() throws Exception {
        when(service.buscar(1L)).thenThrow(new RuntimeException("senha-secreta"));

        mvc.perform(get("/api/lancamentos/1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.codigo").value("ERRO_INTERNO"))
                .andExpect(jsonPath("$.mensagem").value("Erro interno. Tente novamente mais tarde."))
                .andExpect(content().string(not(containsString("senha-secreta"))))
                .andExpect(content().string(not(containsString("RuntimeException"))));
    }
}