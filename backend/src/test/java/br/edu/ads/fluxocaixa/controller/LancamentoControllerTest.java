package br.edu.ads.fluxocaixa.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.Lancamento;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;
import br.edu.ads.fluxocaixa.dto.FiltroLancamentos;
import br.edu.ads.fluxocaixa.dto.ResumoResponse;
import br.edu.ads.fluxocaixa.dto.ResumoResponse.TotalCategoria;
import br.edu.ads.fluxocaixa.exception.DadosInvalidosException;
import br.edu.ads.fluxocaixa.exception.LancamentoFechadoException;
import br.edu.ads.fluxocaixa.exception.LancamentoNaoEncontradoException;
import br.edu.ads.fluxocaixa.exception.RequisicaoInvalidaException;
import br.edu.ads.fluxocaixa.exception.SaldoInsuficienteException;
import br.edu.ads.fluxocaixa.service.LancamentoService;
import br.edu.ads.fluxocaixa.util.LancamentoBuilder;

@WebMvcTest(LancamentoController.class)
class LancamentoControllerTest {

    private static final String JSON_VALIDO = """
            {"descricao":"Salário de dezembro","valor":3500.00,"tipo":"ENTRADA",
             "categoria":"SALARIO","data":"2026-12-05"}""";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LancamentoService service;

    private Lancamento lancamentoComId(long id) {
        return LancamentoBuilder.umLancamentoSalvo()
                .comId(id)
                .comDescricao("Salário de dezembro")
                .entrada("3500.00")
                .naData(LocalDate.of(2026, 12, 5))
                .build();
    }

    static Stream<Arguments> errosDoServico() {
        return Stream.of(
                Arguments.of(new LancamentoNaoEncontradoException(99L), 404, "NAO_ENCONTRADO"),
                Arguments.of(new LancamentoFechadoException(30), 422, "LANCAMENTO_FECHADO"),
                Arguments.of(new SaldoInsuficienteException(), 422, "SALDO_INSUFICIENTE"));
    }

    @Test
    @DisplayName("RF-01: POST devolve 201, Location e o corpo do lançamento")
    void deveCriarLancamento_eDevolver201ComLocation() throws Exception {
        when(service.criar(any())).thenReturn(lancamentoComId(1L));

        mockMvc.perform(post("/api/lancamentos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON_VALIDO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/lancamentos/1")))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.descricao").value("Salário de dezembro"))
                .andExpect(jsonPath("$.valor").value(3500.0))
                .andExpect(jsonPath("$.tipo").value("ENTRADA"))
                .andExpect(jsonPath("$.categoria").value("SALARIO"))
                .andExpect(jsonPath("$.data").value("2026-12-05"));
    }

    @Test
    @DisplayName("RN-01/RN-02: POST inválido devolve 400 VALIDACAO com erro por campo")
    void deveDevolver400_quandoCorpoInvalido() throws Exception {
        String json = """
                {"descricao":"ab","valor":0,"tipo":"ENTRADA","categoria":"SALARIO","data":"2026-12-05"}""";

        mockMvc.perform(post("/api/lancamentos").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.codigo").value("VALIDACAO"))
                .andExpect(jsonPath("$.erros[0].campo").value("descricao"))
                .andExpect(jsonPath("$.erros[0].mensagem").value("deve ter entre 3 e 100 caracteres"))
                .andExpect(jsonPath("$.erros[1].campo").value("valor"))
                .andExpect(jsonPath("$.erros[1].mensagem").value("deve ser maior que zero"));

        verify(service, never()).criar(any());
    }

    @Test
    @DisplayName("RF-01: POST sem campo obrigatório devolve 400 VALIDACAO apontando o campo")
    void deveDevolver400_quandoFaltaCampoObrigatorio() throws Exception {
        String json = """
                {"descricao":"Salário de dezembro","valor":10.00,"categoria":"SALARIO","data":"2026-12-05"}""";

        mockMvc.perform(post("/api/lancamentos").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACAO"))
                .andExpect(jsonPath("$.erros[0].campo").value("tipo"))
                .andExpect(jsonPath("$.erros[0].mensagem").value("é obrigatório"));
    }

    @Test
    @DisplayName("RN-02: POST com 3 casas decimais devolve 400 VALIDACAO sem arredondar")
    void deveDevolver400_quandoValorTemTresCasas() throws Exception {
        String json = """
                {"descricao":"Salário de dezembro","valor":10.999,"tipo":"ENTRADA",
                 "categoria":"SALARIO","data":"2026-12-05"}""";

        mockMvc.perform(post("/api/lancamentos").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACAO"))
                .andExpect(jsonPath("$.erros[0].campo").value("valor"))
                .andExpect(jsonPath("$.erros[0].mensagem").value("deve ter no máximo 2 casas decimais"));

        verify(service, never()).criar(any());
    }

    @Test
    @DisplayName("RN-02: POST com valor acima do máximo devolve 400 VALIDACAO")
    void deveDevolver400_quandoValorAcimaDoMaximo() throws Exception {
        String json = """
                {"descricao":"Salário de dezembro","valor":1000000000.00,"tipo":"ENTRADA",
                 "categoria":"SALARIO","data":"2026-12-05"}""";

        mockMvc.perform(post("/api/lancamentos").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACAO"))
                .andExpect(jsonPath("$.erros[0].campo").value("valor"));
    }

    @Test
    @DisplayName("Contrato: POST com JSON malformado devolve 400 REQUISICAO_INVALIDA")
    void deveDevolver400_quandoJsonMalformado() throws Exception {
        mockMvc.perform(post("/api/lancamentos").contentType(MediaType.APPLICATION_JSON).content("{\"descricao\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA"));

        verify(service, never()).criar(any());
    }

    @Test
    @DisplayName("Contrato: POST com enum desconhecido devolve 400 REQUISICAO_INVALIDA")
    void deveDevolver400_quandoEnumInvalido() throws Exception {
        String json = """
                {"descricao":"Salário de dezembro","valor":10.00,"tipo":"PIX",
                 "categoria":"SALARIO","data":"2026-12-05"}""";

        mockMvc.perform(post("/api/lancamentos").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA"));
    }

    @Test
    @DisplayName("RN-03: data futura rejeitada pelo serviço vira 400 VALIDACAO no campo data")
    void deveDevolver400ComCampoData_quandoServicoRejeitaData() throws Exception {
        when(service.criar(any())).thenThrow(new DadosInvalidosException("data", "não pode ser futura"));

        mockMvc.perform(post("/api/lancamentos").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACAO"))
                .andExpect(jsonPath("$.erros[0].campo").value("data"))
                .andExpect(jsonPath("$.erros[0].mensagem").value("não pode ser futura"));
    }

    @Test
    @DisplayName("RN-04: saldo insuficiente no POST vira 422 SALDO_INSUFICIENTE")
    void deveDevolver422_quandoSaldoInsuficienteNoPost() throws Exception {
        when(service.criar(any())).thenThrow(new SaldoInsuficienteException());

        mockMvc.perform(post("/api/lancamentos").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));
    }

    @Test
    @DisplayName("Contrato: POST sem Content-Type devolve 415 MIDIA_NAO_SUPORTADA")
    void deveDevolver415_quandoFaltaContentType() throws Exception {
        mockMvc.perform(post("/api/lancamentos").content(JSON_VALIDO))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.codigo").value("MIDIA_NAO_SUPORTADA"));
    }

    @Test
    @DisplayName("Contrato: GET que só aceita XML devolve 406")
    void deveDevolver406_quandoClienteSoAceitaXml() throws Exception {
        when(service.listar(any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

        mockMvc.perform(get("/api/lancamentos").accept(MediaType.APPLICATION_XML))
                .andExpect(status().isNotAcceptable());
    }

    @Test
    @DisplayName("RF-02: GET lista devolve a página com conteúdo e metadados")
    void deveListarLancamentos_comMetadadosDePagina() throws Exception {
        when(service.listar(any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(lancamentoComId(1L)), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/lancamentos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo[0].id").value(1))
                .andExpect(jsonPath("$.conteudo[0].descricao").value("Salário de dezembro"))
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.tamanho").value(10))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.totalPaginas").value(1));
    }

    @Test
    @DisplayName("RF-02: filtros e paginação da URL chegam ao serviço")
    void devePassarFiltrosEPaginacaoAoServico() throws Exception {
        when(service.listar(any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(1, 5), 0));

        mockMvc.perform(get("/api/lancamentos")
                        .param("tipo", "SAIDA")
                        .param("categoria", "MORADIA")
                        .param("dataInicio", "2026-12-01")
                        .param("dataFim", "2026-12-31")
                        .param("page", "1")
                        .param("size", "5"))
                .andExpect(status().isOk());

        ArgumentCaptor<FiltroLancamentos> captor = ArgumentCaptor.forClass(FiltroLancamentos.class);
        verify(service).listar(captor.capture(), eq(1), eq(5));
        FiltroLancamentos filtro = captor.getValue();
        assertThat(filtro.tipo()).isEqualTo(TipoLancamento.SAIDA);
        assertThat(filtro.categoria()).isEqualTo(Categoria.MORADIA);
        assertThat(filtro.dataInicio()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(filtro.dataFim()).isEqualTo(LocalDate.of(2026, 12, 31));
    }

    @ParameterizedTest(name = "RF-02: parâmetro {0} inválido devolve 400 REQUISICAO_INVALIDA")
    @ValueSource(strings = { "tipo=XYZ", "categoria=NADA", "dataInicio=31-12-2026", "dataFim=amanha", "page=abc" })
    void deveDevolver400_quandoParametroDaListagemEInvalido(String parametro) throws Exception {
        String[] partes = parametro.split("=");

        mockMvc.perform(get("/api/lancamentos").param(partes[0], partes[1]))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA"));

        verify(service, never()).listar(any(), any(), any());
    }

    @Test
    @DisplayName("RN-07: tamanho de página acima do máximo rejeitado pelo serviço vira 400")
    void deveDevolver400_quandoTamanhoDePaginaAcimaDoMaximo() throws Exception {
        when(service.listar(any(), any(), eq(51)))
                .thenThrow(new RequisicaoInvalidaException("O parâmetro size deve estar entre 1 e 50."));

        mockMvc.perform(get("/api/lancamentos").param("size", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA"))
                .andExpect(jsonPath("$.mensagem").value("O parâmetro size deve estar entre 1 e 50."));
    }

    @Test
    @DisplayName("RF-02: período invertido rejeitado pelo serviço vira 400 REQUISICAO_INVALIDA")
    void deveDevolver400_quandoPeriodoInvertidoNaListagem() throws Exception {
        when(service.listar(any(), any(), any()))
                .thenThrow(new RequisicaoInvalidaException("dataInicio não pode ser posterior a dataFim."));

        mockMvc.perform(get("/api/lancamentos")
                        .param("dataInicio", "2026-12-31")
                        .param("dataFim", "2026-12-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA"));
    }

    @Test
    @DisplayName("RF-03: GET por id devolve 200 com o lançamento")
    void deveBuscarPorId() throws Exception {
        when(service.buscar(1L)).thenReturn(lancamentoComId(1L));

        mockMvc.perform(get("/api/lancamentos/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.descricao").value("Salário de dezembro"))
                .andExpect(jsonPath("$.valor").value(3500.0))
                .andExpect(jsonPath("$.criadoEm").value("2026-12-05T12:00:00Z"));
    }

    @Test
    @DisplayName("RF-03: GET por id inexistente devolve 404 NAO_ENCONTRADO")
    void deveDevolver404_quandoIdNaoExiste() throws Exception {
        when(service.buscar(99L)).thenThrow(new LancamentoNaoEncontradoException(99L));

        mockMvc.perform(get("/api/lancamentos/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"))
                .andExpect(jsonPath("$.mensagem").value("Lançamento 99 não encontrado."));
    }

    @Test
    @DisplayName("RF-03: id não numérico devolve 400 REQUISICAO_INVALIDA")
    void deveDevolver400_quandoIdNaoENumerico() throws Exception {
        mockMvc.perform(get("/api/lancamentos/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA"));
    }

    @Test
    @DisplayName("RF-04: PUT devolve 200 com o lançamento atualizado")
    void deveAtualizarLancamento() throws Exception {
        when(service.atualizar(eq(1L), any())).thenReturn(lancamentoComId(1L));

        mockMvc.perform(put("/api/lancamentos/1").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.descricao").value("Salário de dezembro"));
    }

    @Test
    @DisplayName("RF-04: PUT com corpo inválido devolve 400 VALIDACAO e não chama o serviço")
    void deveDevolver400_quandoPutComCorpoInvalido() throws Exception {
        String json = """
                {"descricao":"  ab ","valor":-5,"tipo":"ENTRADA","categoria":"SALARIO","data":"2026-12-05"}""";

        mockMvc.perform(put("/api/lancamentos/1").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACAO"))
                .andExpect(jsonPath("$.erros[0].campo").value("descricao"))
                .andExpect(jsonPath("$.erros[1].campo").value("valor"));

        verify(service, never()).atualizar(any(), any());
    }

    @ParameterizedTest(name = "RF-04: PUT com {1} {2} do serviço")
    @MethodSource("errosDoServico")
    void deveTraduzirErrosDoServicoNoPut(RuntimeException erro, int statusEsperado, String codigoEsperado)
            throws Exception {
        when(service.atualizar(eq(99L), any())).thenThrow(erro);

        mockMvc.perform(put("/api/lancamentos/99").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().is(statusEsperado))
                .andExpect(jsonPath("$.status").value(statusEsperado))
                .andExpect(jsonPath("$.codigo").value(codigoEsperado));
    }

    @Test
    @DisplayName("RF-05: DELETE devolve 204 sem corpo e chama o serviço")
    void deveExcluirLancamento() throws Exception {
        mockMvc.perform(delete("/api/lancamentos/1"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(service).excluir(1L);
    }

    @ParameterizedTest(name = "RF-05: DELETE com {1} {2} do serviço")
    @MethodSource("errosDoServico")
    void deveTraduzirErrosDoServicoNoDelete(RuntimeException erro, int statusEsperado, String codigoEsperado)
            throws Exception {
        doThrow(erro).when(service).excluir(99L);

        mockMvc.perform(delete("/api/lancamentos/99"))
                .andExpect(status().is(statusEsperado))
                .andExpect(jsonPath("$.status").value(statusEsperado))
                .andExpect(jsonPath("$.codigo").value(codigoEsperado));
    }

    @Test
    @DisplayName("RF-06: GET resumo devolve totais, saldo e totais por categoria")
    void deveDevolverResumo() throws Exception {
        when(service.resumo(any(), any())).thenReturn(new ResumoResponse(
                new BigDecimal("3500.00"), new BigDecimal("1200.00"), new BigDecimal("2300.00"),
                List.of(new TotalCategoria(Categoria.MORADIA, new BigDecimal("0.00"), new BigDecimal("1200.00")))));

        mockMvc.perform(get("/api/lancamentos/resumo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEntradas").value(3500.0))
                .andExpect(jsonPath("$.totalSaidas").value(1200.0))
                .andExpect(jsonPath("$.saldo").value(2300.0))
                .andExpect(jsonPath("$.porCategoria[0].categoria").value("MORADIA"))
                .andExpect(jsonPath("$.porCategoria[0].totalSaidas").value(1200.0));
    }

    @Test
    @DisplayName("RF-06: o resumo repassa só o período ao serviço e ignora o tipo da URL")
    void deveRepassarApenasOPeriodoAoServico_noResumo() throws Exception {
        when(service.resumo(any(), any())).thenReturn(new ResumoResponse(
                BigDecimal.ZERO.setScale(2), BigDecimal.ZERO.setScale(2), BigDecimal.ZERO.setScale(2), List.of()));

        mockMvc.perform(get("/api/lancamentos/resumo")
                        .param("tipo", "SAIDA")
                        .param("dataInicio", "2026-12-01")
                        .param("dataFim", "2026-12-31"))
                .andExpect(status().isOk());

        verify(service).resumo(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));
    }

    @Test
    @DisplayName("RF-06: período invertido no resumo devolve 400 REQUISICAO_INVALIDA")
    void deveDevolver400_quandoPeriodoInvertidoNoResumo() throws Exception {
        when(service.resumo(any(), any()))
                .thenThrow(new RequisicaoInvalidaException("dataInicio não pode ser posterior a dataFim."));

        mockMvc.perform(get("/api/lancamentos/resumo")
                        .param("dataInicio", "2026-12-31")
                        .param("dataFim", "2026-12-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA"));
    }

    @Test
    @DisplayName("Contrato: rota inexistente devolve 404 NAO_ENCONTRADO no formato de erro")
    void deveDevolver404_quandoRotaNaoExiste() throws Exception {
        mockMvc.perform(get("/api/nao-existe"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
    }

    @Test
    @DisplayName("Contrato: método não permitido devolve 405 METODO_NAO_PERMITIDO")
    void deveDevolver405_quandoMetodoNaoPermitido() throws Exception {
        mockMvc.perform(patch("/api/lancamentos/1").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.codigo").value("METODO_NAO_PERMITIDO"));
    }

    @Test
    @DisplayName("Contrato: erro inesperado vira 500 ERRO_INTERNO sem stack trace")
    void deveDevolver500SemDetalhes_quandoErroInesperado() throws Exception {
        when(service.buscar(1L)).thenThrow(new RuntimeException("detalhe secreto do banco"));

        mockMvc.perform(get("/api/lancamentos/1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.codigo").value("ERRO_INTERNO"))
                .andExpect(content().string(not(containsString("detalhe secreto"))))
                .andExpect(content().string(not(containsString("Exception"))));
    }

    @Test
    @DisplayName("Seção 4: CORS libera a origem do front-end em localhost:5173")
    void deveLiberarCorsParaOFrontEnd() throws Exception {
        mockMvc.perform(options("/api/lancamentos")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }
}
