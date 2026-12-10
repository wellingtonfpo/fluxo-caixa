package br.edu.ads.fluxocaixa.controller;

import static br.edu.ads.fluxocaixa.support.LancamentoMother.comId;
import static br.edu.ads.fluxocaixa.support.LancamentoMother.lancamento;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import br.edu.ads.fluxocaixa.domain.Lancamento;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;
import br.edu.ads.fluxocaixa.dto.FiltroLancamentos;
import br.edu.ads.fluxocaixa.dto.LancamentoRequest;
import br.edu.ads.fluxocaixa.dto.ResumoResponse;
import br.edu.ads.fluxocaixa.dto.ResumoResponse.TotalCategoria;
import br.edu.ads.fluxocaixa.exception.DadosInvalidosException;
import br.edu.ads.fluxocaixa.exception.LancamentoFechadoException;
import br.edu.ads.fluxocaixa.exception.LancamentoNaoEncontradoException;
import br.edu.ads.fluxocaixa.exception.RequisicaoInvalidaException;
import br.edu.ads.fluxocaixa.exception.SaldoInsuficienteException;
import br.edu.ads.fluxocaixa.service.LancamentoService;

/** T3: controlador, JSON e tradução de erros com o serviço mockado. */
@WebMvcTest(LancamentoController.class)
class LancamentoControllerTest {

    private static final LocalDate DATA = LocalDate.of(2026, 12, 5);
    private static final String URL = "/api/lancamentos";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private LancamentoService servico;

    private static String corpo(String descricao, String valor, String tipo, String categoria, String data) {
        return """
                {"descricao":%s,"valor":%s,"tipo":%s,"categoria":%s,"data":%s}
                """.formatted(descricao, valor, tipo, categoria, data);
    }

    private static String corpoValido() {
        return corpo("\"Salário de dezembro\"", "3500.00", "\"ENTRADA\"", "\"SALARIO\"", "\"2026-12-05\"");
    }

    private static Lancamento salario() {
        return comId(lancamento("Salário de dezembro", TipoLancamento.ENTRADA, Categoria.SALARIO, "3500.00", DATA), 1L);
    }

    private ResultActions enviarJson(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req,
                                     String json) throws Exception {
        return mvc.perform(req.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static void esperarErro(ResultActions resultado, int status, String codigo) throws Exception {
        resultado.andExpect(status().is(status))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.codigo").value(codigo))
                .andExpect(jsonPath("$.mensagem").isNotEmpty());
    }

    @Nested
    @DisplayName("POST /api/lancamentos")
    class Criar {

        @Test
        @DisplayName("RF-01: 201 com o lançamento no corpo e cabeçalho Location")
        void deveResponder201_comLocationECorpo() throws Exception {
            when(servico.criar(any())).thenReturn(salario());

            enviarJson(post(URL), corpoValido())
                    .andExpect(status().isCreated())
                    .andExpect(header().string("Location", "/api/lancamentos/1"))
                    .andExpect(jsonPath("$.id").value(1))
                    .andExpect(jsonPath("$.descricao").value("Salário de dezembro"))
                    .andExpect(jsonPath("$.valor").value(3500.00))
                    .andExpect(jsonPath("$.tipo").value("ENTRADA"))
                    .andExpect(jsonPath("$.categoria").value("SALARIO"))
                    .andExpect(jsonPath("$.data").value("2026-12-05"))
                    .andExpect(jsonPath("$.criadoEm").value("2026-12-01T12:00:00Z"));
        }

        @Test
        @DisplayName("RN-01: a descrição chega aparada ao serviço")
        void deveRepassarDescricaoAparada_aoServico() throws Exception {
            when(servico.criar(any())).thenReturn(salario());

            enviarJson(post(URL), corpo("\"  Mercado  \"", "10.00", "\"SAIDA\"", "\"ALIMENTACAO\"", "\"2026-12-05\""))
                    .andExpect(status().isCreated());

            ArgumentCaptor<LancamentoRequest> captor = ArgumentCaptor.forClass(LancamentoRequest.class);
            verify(servico).criar(captor.capture());
            org.assertj.core.api.Assertions.assertThat(captor.getValue().descricao()).isEqualTo("Mercado");
        }

        @Test
        @DisplayName("RN-01/RN-02: validação campo a campo devolve 400 VALIDACAO com a lista ordenada de erros")
        void deveResponder400_comErrosPorCampo() throws Exception {
            String invalido = corpo("\"ab\"", "0", "\"ENTRADA\"", "\"SALARIO\"", "\"2026-12-05\"");

            ResultActions resultado = enviarJson(post(URL), invalido);

            esperarErro(resultado, 400, "VALIDACAO");
            resultado.andExpect(jsonPath("$.erros", hasSize(2)))
                    .andExpect(jsonPath("$.erros[0].campo").value("descricao"))
                    .andExpect(jsonPath("$.erros[0].mensagem").value("deve ter entre 3 e 100 caracteres"))
                    .andExpect(jsonPath("$.erros[1].campo").value("valor"))
                    .andExpect(jsonPath("$.erros[1].mensagem").value("deve ser maior que zero"));
            verifyNoInteractions(servico);
        }

        @Test
        @DisplayName("RF-01: campos ausentes geram um erro para cada campo obrigatório")
        void deveResponder400_quandoCamposAusentes() throws Exception {
            ResultActions resultado = enviarJson(post(URL), "{}");

            esperarErro(resultado, 400, "VALIDACAO");
            resultado.andExpect(jsonPath("$.erros", hasSize(5)));
            verifyNoInteractions(servico);
        }

        @Test
        @DisplayName("RN-02: valor com 3 casas decimais é recusado, não arredondado")
        void deveResponder400_quandoValorTemTresCasas() throws Exception {
            ResultActions resultado = enviarJson(post(URL),
                    corpo("\"Descrição\"", "10.999", "\"ENTRADA\"", "\"SALARIO\"", "\"2026-12-05\""));

            esperarErro(resultado, 400, "VALIDACAO");
            resultado.andExpect(jsonPath("$.erros[0].mensagem").value("deve ter no máximo 2 casas decimais"));
            verifyNoInteractions(servico);
        }

        @Test
        @DisplayName("RN-03: data inválida detectada no serviço vira 400 VALIDACAO com o campo data")
        void deveResponder400_quandoServicoRecusaData() throws Exception {
            when(servico.criar(any())).thenThrow(new DadosInvalidosException("data", "não pode ser futura"));

            ResultActions resultado = enviarJson(post(URL), corpoValido());

            esperarErro(resultado, 400, "VALIDACAO");
            resultado.andExpect(jsonPath("$.erros[0].campo").value("data"))
                    .andExpect(jsonPath("$.erros[0].mensagem").value("não pode ser futura"));
        }

        @Test
        @DisplayName("Contrato: JSON malformado devolve 400 REQUISICAO_INVALIDA")
        void deveResponder400_quandoJsonMalformado() throws Exception {
            ResultActions resultado = enviarJson(post(URL), "{\"descricao\": \"sem fechar\"");

            esperarErro(resultado, 400, "REQUISICAO_INVALIDA");
            verifyNoInteractions(servico);
        }

        @Test
        @DisplayName("Contrato: enum desconhecido no corpo devolve 400 REQUISICAO_INVALIDA")
        void deveResponder400_quandoEnumDesconhecido() throws Exception {
            ResultActions resultado = enviarJson(post(URL),
                    corpo("\"Descrição\"", "10.00", "\"TRANSFERENCIA\"", "\"SALARIO\"", "\"2026-12-05\""));

            esperarErro(resultado, 400, "REQUISICAO_INVALIDA");
            verifyNoInteractions(servico);
        }

        @Test
        @DisplayName("Contrato: corpo sem Content-Type JSON devolve 415 MIDIA_NAO_SUPORTADA")
        void deveResponder415_quandoSemContentTypeJson() throws Exception {
            ResultActions resultado = mvc.perform(post(URL).contentType(MediaType.TEXT_PLAIN).content(corpoValido()));

            esperarErro(resultado, 415, "MIDIA_NAO_SUPORTADA");
            verifyNoInteractions(servico);
        }

        @Test
        @DisplayName("RN-04: SaldoInsuficienteException vira 422 SALDO_INSUFICIENTE")
        void deveResponder422_quandoSaldoInsuficiente() throws Exception {
            when(servico.criar(any())).thenThrow(new SaldoInsuficienteException());

            ResultActions resultado = enviarJson(post(URL), corpoValido());

            esperarErro(resultado, 422, "SALDO_INSUFICIENTE");
            resultado.andExpect(jsonPath("$.mensagem").value("A operação deixaria o saldo negativo."))
                    .andExpect(jsonPath("$.erros", empty()));
        }
    }

    @Nested
    @DisplayName("GET /api/lancamentos")
    class Listar {

        @Test
        @DisplayName("RF-02: 200 com a página no formato do contrato e filtros repassados ao serviço")
        void deveResponder200_comPaginaEFiltros() throws Exception {
            var pagina = new PageImpl<>(List.of(salario()), PageRequest.of(1, 5), 6);
            when(servico.listar(any(), eq(1), eq(5))).thenReturn(pagina);

            mvc.perform(get(URL).param("tipo", "ENTRADA").param("categoria", "SALARIO")
                            .param("dataInicio", "2026-12-01").param("dataFim", "2026-12-31")
                            .param("page", "1").param("size", "5"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.conteudo", hasSize(1)))
                    .andExpect(jsonPath("$.conteudo[0].descricao").value("Salário de dezembro"))
                    .andExpect(jsonPath("$.pagina").value(1))
                    .andExpect(jsonPath("$.tamanho").value(5))
                    .andExpect(jsonPath("$.totalElementos").value(6))
                    .andExpect(jsonPath("$.totalPaginas").value(2));

            verify(servico).listar(new FiltroLancamentos(TipoLancamento.ENTRADA, Categoria.SALARIO,
                    LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)), 1, 5);
        }

        @Test
        @DisplayName("RN-07: size acima de 50 devolve 400 REQUISICAO_INVALIDA")
        void deveResponder400_quandoSizeAcimaDe50() throws Exception {
            when(servico.listar(any(), any(), eq(51)))
                    .thenThrow(new RequisicaoInvalidaException("O parâmetro size deve estar entre 1 e 50."));

            esperarErro(mvc.perform(get(URL).param("size", "51")), 400, "REQUISICAO_INVALIDA");
        }

        @Test
        @DisplayName("RF-02: dataInicio posterior a dataFim devolve 400 REQUISICAO_INVALIDA")
        void deveResponder400_quandoPeriodoInvertido() throws Exception {
            when(servico.listar(any(), any(), any()))
                    .thenThrow(new RequisicaoInvalidaException("dataInicio não pode ser posterior a dataFim."));

            ResultActions resultado = mvc.perform(get(URL).param("dataInicio", "2026-12-10").param("dataFim", "2026-12-01"));

            esperarErro(resultado, 400, "REQUISICAO_INVALIDA");
            resultado.andExpect(jsonPath("$.mensagem").value("dataInicio não pode ser posterior a dataFim."));
        }

        @Test
        @DisplayName("Contrato: enum inválido em parâmetro de consulta devolve 400 REQUISICAO_INVALIDA")
        void deveResponder400_quandoTipoInvalidoNaQuery() throws Exception {
            esperarErro(mvc.perform(get(URL).param("tipo", "XPTO")), 400, "REQUISICAO_INVALIDA");
            verifyNoInteractions(servico);
        }

        @Test
        @DisplayName("Contrato: data em formato inválido devolve 400 REQUISICAO_INVALIDA")
        void deveResponder400_quandoDataComFormatoInvalido() throws Exception {
            esperarErro(mvc.perform(get(URL).param("dataInicio", "05/12/2026")), 400, "REQUISICAO_INVALIDA");
            verifyNoInteractions(servico);
        }
    }

    @Nested
    @DisplayName("GET /api/lancamentos/{id}")
    class Buscar {

        @Test
        @DisplayName("RF-03: 200 com o lançamento")
        void deveResponder200_quandoIdExiste() throws Exception {
            when(servico.buscar(1L)).thenReturn(salario());

            mvc.perform(get(URL + "/1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(1))
                    .andExpect(jsonPath("$.descricao").value("Salário de dezembro"));
        }

        @Test
        @DisplayName("RF-03: id inexistente vira 404 NAO_ENCONTRADO")
        void deveResponder404_quandoIdNaoExiste() throws Exception {
            when(servico.buscar(99L)).thenThrow(new LancamentoNaoEncontradoException(99L));

            ResultActions resultado = mvc.perform(get(URL + "/99"));

            esperarErro(resultado, 404, "NAO_ENCONTRADO");
            resultado.andExpect(jsonPath("$.mensagem").value("Lançamento 99 não encontrado."));
        }

        @Test
        @DisplayName("Contrato: id não numérico devolve 400 REQUISICAO_INVALIDA")
        void deveResponder400_quandoIdNaoNumerico() throws Exception {
            esperarErro(mvc.perform(get(URL + "/abc")), 400, "REQUISICAO_INVALIDA");
            verifyNoInteractions(servico);
        }
    }

    @Nested
    @DisplayName("PUT /api/lancamentos/{id}")
    class Atualizar {

        @Test
        @DisplayName("RF-04: 200 com o lançamento atualizado")
        void deveResponder200_comLancamentoAtualizado() throws Exception {
            when(servico.atualizar(eq(1L), any())).thenReturn(salario());

            enviarJson(put(URL + "/1"), corpoValido())
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(1))
                    .andExpect(jsonPath("$.valor").value(3500.00));
        }

        @Test
        @DisplayName("RF-04: corpo inválido devolve 400 VALIDACAO sem chamar o serviço")
        void deveResponder400_quandoCorpoInvalido() throws Exception {
            ResultActions resultado = enviarJson(put(URL + "/1"),
                    corpo("\"   \"", "10.00", "\"ENTRADA\"", "\"SALARIO\"", "\"2026-12-05\""));

            esperarErro(resultado, 400, "VALIDACAO");
            resultado.andExpect(jsonPath("$.erros[0].campo").value("descricao"));
            verify(servico, never()).atualizar(any(), any());
        }

        @Test
        @DisplayName("RF-04: id inexistente vira 404 NAO_ENCONTRADO")
        void deveResponder404_quandoIdNaoExiste() throws Exception {
            when(servico.atualizar(eq(99L), any())).thenThrow(new LancamentoNaoEncontradoException(99L));

            esperarErro(enviarJson(put(URL + "/99"), corpoValido()), 404, "NAO_ENCONTRADO");
        }

        @Test
        @DisplayName("RN-05: LancamentoFechadoException vira 422 LANCAMENTO_FECHADO")
        void deveResponder422_quandoLancamentoFechado() throws Exception {
            when(servico.atualizar(eq(1L), any())).thenThrow(new LancamentoFechadoException(30));

            ResultActions resultado = enviarJson(put(URL + "/1"), corpoValido());

            esperarErro(resultado, 422, "LANCAMENTO_FECHADO");
            resultado.andExpect(jsonPath("$.mensagem", containsString("30 dias")));
        }

        @Test
        @DisplayName("RN-04: edição que zeraria o saldo para negativo vira 422 SALDO_INSUFICIENTE")
        void deveResponder422_quandoEdicaoDeixaSaldoNegativo() throws Exception {
            when(servico.atualizar(eq(1L), any())).thenThrow(new SaldoInsuficienteException());

            esperarErro(enviarJson(put(URL + "/1"), corpoValido()), 422, "SALDO_INSUFICIENTE");
        }
    }

    @Nested
    @DisplayName("DELETE /api/lancamentos/{id}")
    class Excluir {

        @Test
        @DisplayName("RF-05: 204 sem corpo")
        void deveResponder204_semCorpo() throws Exception {
            mvc.perform(delete(URL + "/1"))
                    .andExpect(status().isNoContent())
                    .andExpect(content().string(""));

            verify(servico).excluir(1L);
        }

        @Test
        @DisplayName("RF-05: id inexistente vira 404 NAO_ENCONTRADO")
        void deveResponder404_quandoIdNaoExiste() throws Exception {
            doThrow(new LancamentoNaoEncontradoException(99L)).when(servico).excluir(99L);

            esperarErro(mvc.perform(delete(URL + "/99")), 404, "NAO_ENCONTRADO");
        }

        @Test
        @DisplayName("RN-05: exclusão de lançamento fechado vira 422 LANCAMENTO_FECHADO")
        void deveResponder422_quandoLancamentoFechado() throws Exception {
            doThrow(new LancamentoFechadoException(30)).when(servico).excluir(1L);

            esperarErro(mvc.perform(delete(URL + "/1")), 422, "LANCAMENTO_FECHADO");
        }

        @Test
        @DisplayName("RN-04: exclusão que deixaria o saldo negativo vira 422 SALDO_INSUFICIENTE")
        void deveResponder422_quandoSaldoInsuficiente() throws Exception {
            doThrow(new SaldoInsuficienteException()).when(servico).excluir(1L);

            esperarErro(mvc.perform(delete(URL + "/1")), 422, "SALDO_INSUFICIENTE");
        }
    }

    @Nested
    @DisplayName("GET /api/lancamentos/resumo")
    class Resumo {

        @Test
        @DisplayName("RF-06: 200 com totais e categorias no formato do contrato")
        void deveResponder200_comResumo() throws Exception {
            var resumo = new ResumoResponse(new BigDecimal("3500.00"), new BigDecimal("1200.50"),
                    new BigDecimal("2299.50"), List.of(
                            new TotalCategoria(Categoria.MORADIA, new BigDecimal("0.00"), new BigDecimal("1200.50")),
                            new TotalCategoria(Categoria.SALARIO, new BigDecimal("3500.00"), new BigDecimal("0.00"))));
            when(servico.resumo(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31))).thenReturn(resumo);

            mvc.perform(get(URL + "/resumo").param("dataInicio", "2026-12-01").param("dataFim", "2026-12-31")
                            .param("tipo", "SAIDA").param("page", "3"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalEntradas").value(3500.00))
                    .andExpect(jsonPath("$.totalSaidas").value(1200.50))
                    .andExpect(jsonPath("$.saldo").value(2299.50))
                    .andExpect(jsonPath("$.porCategoria", hasSize(2)))
                    .andExpect(jsonPath("$.porCategoria[0].categoria").value("MORADIA"))
                    .andExpect(jsonPath("$.porCategoria[0].totalSaidas").value(1200.50));
        }

        @Test
        @DisplayName("RF-06: período invertido devolve 400 REQUISICAO_INVALIDA")
        void deveResponder400_quandoPeriodoInvertido() throws Exception {
            when(servico.resumo(any(), any()))
                    .thenThrow(new RequisicaoInvalidaException("dataInicio não pode ser posterior a dataFim."));

            esperarErro(mvc.perform(get(URL + "/resumo").param("dataInicio", "2026-12-10").param("dataFim", "2026-12-01")),
                    400, "REQUISICAO_INVALIDA");
        }
    }

    @Nested
    @DisplayName("Erros genéricos do contrato")
    class ErrosGenericos {

        @Test
        @DisplayName("Contrato: erro inesperado vira 500 ERRO_INTERNO sem stack trace nem mensagem da exceção")
        void deveResponder500_semVazarDetalhes() throws Exception {
            when(servico.buscar(1L)).thenThrow(new IllegalStateException("falha secreta no banco xyz"));

            ResultActions resultado = mvc.perform(get(URL + "/1"));

            esperarErro(resultado, 500, "ERRO_INTERNO");
            resultado.andExpect(jsonPath("$.mensagem").value("Erro interno. Tente novamente mais tarde."))
                    .andExpect(jsonPath("$.trace").doesNotExist())
                    .andExpect(content().string(not(containsString("falha secreta"))))
                    .andExpect(content().string(not(containsString("IllegalStateException"))));
        }

        @Test
        @DisplayName("Contrato: rota inexistente devolve 404 NAO_ENCONTRADO")
        void deveResponder404_quandoRotaInexistente() throws Exception {
            esperarErro(mvc.perform(get("/api/nao-existe")), 404, "NAO_ENCONTRADO");
        }

        @Test
        @DisplayName("Contrato: método não suportado devolve 405 METODO_NAO_PERMITIDO")
        void deveResponder405_quandoMetodoNaoSuportado() throws Exception {
            esperarErro(mvc.perform(patch(URL + "/1")), 405, "METODO_NAO_PERMITIDO");
        }
    }
}
