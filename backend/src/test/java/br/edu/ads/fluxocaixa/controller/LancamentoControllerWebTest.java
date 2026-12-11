package br.edu.ads.fluxocaixa.controller;

import static br.edu.ads.fluxocaixa.support.LancamentoBuilder.umLancamento;
import static br.edu.ads.fluxocaixa.support.LancamentoBuilder.umaEntrada;
import static br.edu.ads.fluxocaixa.support.LancamentoBuilder.umaSaida;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;
import br.edu.ads.fluxocaixa.dto.FiltroLancamentos;
import br.edu.ads.fluxocaixa.dto.LancamentoRequest;
import br.edu.ads.fluxocaixa.dto.ResumoResponse;
import br.edu.ads.fluxocaixa.exception.DadosInvalidosException;
import br.edu.ads.fluxocaixa.exception.LancamentoFechadoException;
import br.edu.ads.fluxocaixa.exception.LancamentoNaoEncontradoException;
import br.edu.ads.fluxocaixa.exception.RequisicaoInvalidaException;
import br.edu.ads.fluxocaixa.exception.SaldoInsuficienteException;
import br.edu.ads.fluxocaixa.service.LancamentoService;

/** T3 – camada web: controlador, JSON, validação e tradução de erros, com o serviço mockado. */
@WebMvcTest(LancamentoController.class)
class LancamentoControllerWebTest {

    private static final String URL = "/api/lancamentos";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private LancamentoService service;

    private ResultActions postJson(String json) throws Exception {
        return mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions putJson(long id, String json) throws Exception {
        return mvc.perform(put(URL + "/" + id).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static ResultActions erroPadrao(ResultActions r, int status, String codigo) throws Exception {
        return r.andExpect(status().is(status))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.codigo").value(codigo))
                .andExpect(jsonPath("$.mensagem").isNotEmpty());
    }

    // =================================================================== POST

    @Nested
    @DisplayName("RF-01: POST /api/lancamentos")
    class Criar {

        @Test
        void deveResponder201ComLocationECorpo_quandoDadosValidos() throws Exception {
            when(service.criar(any())).thenReturn(umaEntrada("3500.00").comId(1L)
                    .comDescricao("Salário de dezembro").comData(LocalDate.of(2026, 12, 5)).build());

            postJson(umaEntrada("3500.00").buildJson())
                    .andExpect(status().isCreated())
                    .andExpect(header().string("Location", endsWith("/api/lancamentos/1")))
                    .andExpect(jsonPath("$.id").value(1))
                    .andExpect(jsonPath("$.descricao").value("Salário de dezembro"))
                    .andExpect(jsonPath("$.valor").value(3500.00))
                    .andExpect(jsonPath("$.tipo").value("ENTRADA"))
                    .andExpect(jsonPath("$.categoria").value("SALARIO"))
                    .andExpect(jsonPath("$.data").value("2026-12-05"))
                    .andExpect(jsonPath("$.criadoEm").value("2026-12-10T15:00:00Z"));
        }

        @Test
        @DisplayName("RN-01: a descrição chega ao serviço já aparada")
        void deveEntregarDescricaoAparadaAoServico() throws Exception {
            when(service.criar(any())).thenReturn(umaEntrada("10.00").comId(1L).build());

            postJson(umaEntrada("10.00").comDescricao("   Aluguel   ").buildJson()).andExpect(status().isCreated());

            var captor = ArgumentCaptor.forClass(LancamentoRequest.class);
            verify(service).criar(captor.capture());
            assertThat(captor.getValue().descricao()).isEqualTo("Aluguel");
        }

        @Test
        @DisplayName("RN-01/RN-02: validação campo a campo, em ordem, sem chamar o serviço")
        void deveResponder400ComErrosPorCampo_quandoDescricaoCurtaEValorZero() throws Exception {
            erroPadrao(postJson(umLancamento().comDescricao("ab").comValor("0").buildJson()), 400, "VALIDACAO")
                    .andExpect(jsonPath("$.mensagem").value("Dados inválidos."))
                    .andExpect(jsonPath("$.erros.length()").value(2))
                    .andExpect(jsonPath("$.erros[0].campo").value("descricao"))
                    .andExpect(jsonPath("$.erros[0].mensagem").value("deve ter entre 3 e 100 caracteres"))
                    .andExpect(jsonPath("$.erros[1].campo").value("valor"))
                    .andExpect(jsonPath("$.erros[1].mensagem").value("deve ser maior que zero"));
            verifyNoInteractions(service);
        }

        @Test
        @DisplayName("RN-02: valor com 3 casas é recusado com 400")
        void deveResponder400_quandoValorComTresCasas() throws Exception {
            postJson(umLancamento().comValor("10.999").buildJson())
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.codigo").value("VALIDACAO"))
                    .andExpect(jsonPath("$.erros[0].campo").value("valor"))
                    .andExpect(jsonPath("$.erros[0].mensagem").value("deve ter no máximo 2 casas decimais"));
            verify(service, never()).criar(any());
        }

        @Test
        void deveResponder400_quandoCampoObrigatorioAusente() throws Exception {
            postJson("""
                    {"descricao":"Mercado","valor":10.00,"tipo":"SAIDA","categoria":"ALIMENTACAO"}""")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.erros[0].campo").value("data"))
                    .andExpect(jsonPath("$.erros[0].mensagem").value("é obrigatória"));
        }

        @Test
        @DisplayName("RN-03: data inválida detectada no serviço vira 400 VALIDACAO com o campo data")
        void deveResponder400_quandoServicoRecusaData() throws Exception {
            when(service.criar(any())).thenThrow(new DadosInvalidosException("data", "não pode ser futura"));

            erroPadrao(postJson(umLancamento().buildJson()), 400, "VALIDACAO")
                    .andExpect(jsonPath("$.erros[0].campo").value("data"))
                    .andExpect(jsonPath("$.erros[0].mensagem").value("não pode ser futura"));
        }

        @Test
        void deveResponder400RequisicaoInvalida_quandoJsonMalformado() throws Exception {
            erroPadrao(postJson("{\"descricao\": \"Mercado\", "), 400, "REQUISICAO_INVALIDA");
            verifyNoInteractions(service);
        }

        @Test
        void deveResponder400RequisicaoInvalida_quandoEnumDesconhecido() throws Exception {
            String json = umLancamento().buildJson().replace("\"ENTRADA\"", "\"PIX\"");

            erroPadrao(postJson(json), 400, "REQUISICAO_INVALIDA");
            verifyNoInteractions(service);
        }

        @Test
        void deveResponder415_quandoSemContentTypeJson() throws Exception {
            erroPadrao(mvc.perform(post(URL).contentType(MediaType.TEXT_PLAIN).content(umLancamento().buildJson())),
                    415, "MIDIA_NAO_SUPORTADA");
        }

        @Test
        @DisplayName("RN-04: SaldoInsuficienteException vira 422 SALDO_INSUFICIENTE")
        void deveResponder422_quandoSaldoInsuficiente() throws Exception {
            when(service.criar(any())).thenThrow(new SaldoInsuficienteException());

            erroPadrao(postJson(umaSaida("10.00").buildJson()), 422, "SALDO_INSUFICIENTE");
        }
    }

    // =================================================================== GET lista

    @Nested
    @DisplayName("RF-02: GET /api/lancamentos")
    class Listar {

        @Test
        void deveResponder200ComPaginaEFiltrosRepassados() throws Exception {
            when(service.listar(any(), eq(1), eq(5))).thenReturn(new PageImpl<>(
                    List.of(umaSaida("12.30").comId(9L).build()), PageRequest.of(1, 5), 6));

            mvc.perform(get(URL).param("tipo", "SAIDA").param("categoria", "MORADIA")
                            .param("dataInicio", "2026-12-01").param("dataFim", "2026-12-10")
                            .param("page", "1").param("size", "5"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.conteudo.length()").value(1))
                    .andExpect(jsonPath("$.conteudo[0].id").value(9))
                    .andExpect(jsonPath("$.conteudo[0].valor").value(12.30))
                    .andExpect(jsonPath("$.pagina").value(1))
                    .andExpect(jsonPath("$.tamanho").value(5))
                    .andExpect(jsonPath("$.totalElementos").value(6))
                    .andExpect(jsonPath("$.totalPaginas").value(2));

            var captor = ArgumentCaptor.forClass(FiltroLancamentos.class);
            verify(service).listar(captor.capture(), eq(1), eq(5));
            assertThat(captor.getValue()).isEqualTo(new FiltroLancamentos(TipoLancamento.SAIDA, Categoria.MORADIA,
                    LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 10)));
        }

        @Test
        @DisplayName("RN-07: size acima de 50 vira 400 REQUISICAO_INVALIDA")
        void deveResponder400_quandoSizeAcimaDe50() throws Exception {
            when(service.listar(any(), isNull(), eq(51)))
                    .thenThrow(new RequisicaoInvalidaException("O parâmetro size deve estar entre 1 e 50."));

            erroPadrao(mvc.perform(get(URL).param("size", "51")), 400, "REQUISICAO_INVALIDA");
        }

        @Test
        void deveResponder400_quandoDataInicioPosteriorADataFim() throws Exception {
            when(service.listar(any(), any(), any()))
                    .thenThrow(new RequisicaoInvalidaException("dataInicio não pode ser posterior a dataFim."));

            mvc.perform(get(URL).param("dataInicio", "2026-12-10").param("dataFim", "2026-12-01"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA"))
                    .andExpect(jsonPath("$.mensagem").value("dataInicio não pode ser posterior a dataFim."));
        }

        @Test
        void deveResponder400_quandoDataEmFormatoInvalido() throws Exception {
            erroPadrao(mvc.perform(get(URL).param("dataInicio", "10/12/2026")), 400, "REQUISICAO_INVALIDA");
            verifyNoInteractions(service);
        }

        @Test
        void deveResponder400_quandoTipoDoFiltroInvalido() throws Exception {
            erroPadrao(mvc.perform(get(URL).param("tipo", "PIX")), 400, "REQUISICAO_INVALIDA");
            verifyNoInteractions(service);
        }
    }

    // =================================================================== GET id

    @Nested
    @DisplayName("RF-03: GET /api/lancamentos/{id}")
    class Buscar {

        @Test
        void deveResponder200_quandoIdExiste() throws Exception {
            when(service.buscar(4L)).thenReturn(umaSaida("80.00").comId(4L).build());

            mvc.perform(get(URL + "/4"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(4))
                    .andExpect(jsonPath("$.tipo").value("SAIDA"));
        }

        @Test
        void deveResponder404_quandoIdNaoExiste() throws Exception {
            when(service.buscar(99L)).thenThrow(new LancamentoNaoEncontradoException(99L));

            erroPadrao(mvc.perform(get(URL + "/99")), 404, "NAO_ENCONTRADO");
        }

        @Test
        void deveResponder400_quandoIdNaoNumerico() throws Exception {
            erroPadrao(mvc.perform(get(URL + "/abc")), 400, "REQUISICAO_INVALIDA");
        }
    }

    // =================================================================== PUT

    @Nested
    @DisplayName("RF-04: PUT /api/lancamentos/{id}")
    class Atualizar {

        @Test
        void deveResponder200ComLancamentoAtualizado() throws Exception {
            when(service.atualizar(eq(1L), any())).thenReturn(umaSaida("70.00").comId(1L).comDescricao("Luz").build());

            putJson(1L, umaSaida("70.00").comDescricao("Luz").buildJson())
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(1))
                    .andExpect(jsonPath("$.descricao").value("Luz"))
                    .andExpect(jsonPath("$.valor").value(70.00));
        }

        @Test
        void deveResponder400_quandoCorpoInvalido() throws Exception {
            erroPadrao(putJson(1L, umLancamento().comDescricao("  ").buildJson()), 400, "VALIDACAO");
            verify(service, never()).atualizar(anyLong(), any());
        }

        @Test
        void deveResponder404_quandoIdNaoExiste() throws Exception {
            when(service.atualizar(eq(9L), any())).thenThrow(new LancamentoNaoEncontradoException(9L));

            erroPadrao(putJson(9L, umLancamento().buildJson()), 404, "NAO_ENCONTRADO");
        }

        @Test
        @DisplayName("RN-05: LancamentoFechadoException vira 422 LANCAMENTO_FECHADO")
        void deveResponder422_quandoLancamentoFechado() throws Exception {
            when(service.atualizar(eq(1L), any())).thenThrow(new LancamentoFechadoException(30));

            erroPadrao(putJson(1L, umLancamento().buildJson()), 422, "LANCAMENTO_FECHADO");
        }

        @Test
        void deveResponder422_quandoEdicaoDeixariaSaldoNegativo() throws Exception {
            when(service.atualizar(eq(1L), any())).thenThrow(new SaldoInsuficienteException());

            erroPadrao(putJson(1L, umLancamento().buildJson()), 422, "SALDO_INSUFICIENTE");
        }
    }

    // =================================================================== DELETE

    @Nested
    @DisplayName("RF-05: DELETE /api/lancamentos/{id}")
    class Excluir {

        @Test
        void deveResponder204SemCorpo() throws Exception {
            mvc.perform(delete(URL + "/3"))
                    .andExpect(status().isNoContent())
                    .andExpect(content().string(""));
            verify(service).excluir(3L);
        }

        @Test
        void deveResponder404_quandoIdNaoExiste() throws Exception {
            doThrow(new LancamentoNaoEncontradoException(3L)).when(service).excluir(3L);

            erroPadrao(mvc.perform(delete(URL + "/3")), 404, "NAO_ENCONTRADO");
        }

        @Test
        void deveResponder422_quandoLancamentoFechado() throws Exception {
            doThrow(new LancamentoFechadoException(30)).when(service).excluir(3L);

            erroPadrao(mvc.perform(delete(URL + "/3")), 422, "LANCAMENTO_FECHADO");
        }

        @Test
        void deveResponder422_quandoExclusaoDeixariaSaldoNegativo() throws Exception {
            doThrow(new SaldoInsuficienteException()).when(service).excluir(3L);

            erroPadrao(mvc.perform(delete(URL + "/3")), 422, "SALDO_INSUFICIENTE");
        }
    }

    // =================================================================== resumo

    @Nested
    @DisplayName("RF-06: GET /api/lancamentos/resumo")
    class Resumo {

        @Test
        void deveResponder200ComResumoNoFormatoDoContrato() throws Exception {
            when(service.resumo(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31))).thenReturn(new ResumoResponse(
                    new BigDecimal("3500.00"), new BigDecimal("1200.50"), new BigDecimal("2299.50"),
                    List.of(new ResumoResponse.TotalCategoria(Categoria.MORADIA, new BigDecimal("0.00"), new BigDecimal("1200.50")),
                            new ResumoResponse.TotalCategoria(Categoria.SALARIO, new BigDecimal("3500.00"), new BigDecimal("0.00")))));

            mvc.perform(get(URL + "/resumo").param("dataInicio", "2026-12-01").param("dataFim", "2026-12-31")
                            .param("tipo", "SAIDA"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalEntradas").value(3500.00))
                    .andExpect(jsonPath("$.totalSaidas").value(1200.50))
                    .andExpect(jsonPath("$.saldo").value(2299.50))
                    .andExpect(jsonPath("$.porCategoria[0].categoria").value("MORADIA"))
                    .andExpect(jsonPath("$.porCategoria[1].categoria").value("SALARIO"))
                    .andExpect(jsonPath("$.porCategoria[1].totalEntradas").value(3500.00));
        }

        @Test
        void deveResponder400_quandoPeriodoInvertido() throws Exception {
            when(service.resumo(any(), any())).thenThrow(new RequisicaoInvalidaException("dataInicio não pode ser posterior a dataFim."));

            erroPadrao(mvc.perform(get(URL + "/resumo").param("dataInicio", "2026-12-10").param("dataFim", "2026-12-01")),
                    400, "REQUISICAO_INVALIDA");
        }
    }

    // =================================================================== erros gerais

    @Test
    @DisplayName("Erro inesperado vira 500 ERRO_INTERNO sem vazar stack trace nem mensagem da exceção")
    void deveResponder500SemVazarDetalhes_quandoErroInesperado() throws Exception {
        when(service.buscar(1L)).thenThrow(new IllegalStateException("detalhe interno secreto"));

        mvc.perform(get(URL + "/1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.codigo").value("ERRO_INTERNO"))
                .andExpect(jsonPath("$.mensagem").value("Erro interno. Tente novamente mais tarde."))
                .andExpect(content().string(not(containsString("secreto"))))
                .andExpect(content().string(not(containsString("IllegalStateException"))))
                .andExpect(content().string(not(containsString("trace"))));
    }

    @Test
    void deveResponder405_quandoMetodoNaoSuportado() throws Exception {
        erroPadrao(mvc.perform(patch(URL + "/1")), 405, "METODO_NAO_PERMITIDO");
    }

    @Test
    void deveResponder404_quandoRotaInexistente() throws Exception {
        erroPadrao(mvc.perform(get("/api/rota-que-nao-existe")), 404, "NAO_ENCONTRADO");
    }

    @Test
    @DisplayName("CORS liberado para http://localhost:5173")
    void deveLiberarCors_paraOFrontEnd() throws Exception {
        mvc.perform(options(URL)
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }
}
