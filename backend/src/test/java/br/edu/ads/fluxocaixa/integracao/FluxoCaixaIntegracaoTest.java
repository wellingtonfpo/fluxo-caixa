package br.edu.ads.fluxocaixa.integracao;

import static br.edu.ads.fluxocaixa.support.LancamentoBuilder.umLancamento;
import static br.edu.ads.fluxocaixa.support.LancamentoBuilder.umaEntrada;
import static br.edu.ads.fluxocaixa.support.LancamentoBuilder.umaSaida;
import static br.edu.ads.fluxocaixa.support.RelogioFixo.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.repository.LancamentoRepository;
import br.edu.ads.fluxocaixa.support.LancamentoBuilder;
import br.edu.ads.fluxocaixa.support.RelogioFixo;

/**
 * T4 – aplicação completa (controlador + serviço + repositório + H2), sem mocks.
 * O único dublê é o Clock, fixado em 10/12/2026 por uma @TestConfiguration.
 */
@SpringBootTest
@AutoConfigureMockMvc
class FluxoCaixaIntegracaoTest {

    @TestConfiguration
    static class RelogioDeTeste {
        @Bean
        @Primary
        Clock relogioFixo() {
            return RelogioFixo.clock();
        }
    }

    private static final String URL = "/api/lancamentos";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private LancamentoRepository repositorio;

    @BeforeEach
    void limparBanco() {
        repositorio.deleteAll();
    }

    // ------------------------------------------------------------ apoio

    private ResultActions enviarPost(LancamentoBuilder b) throws Exception {
        return mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(b.buildJson()));
    }

    private ResultActions enviarPut(long id, LancamentoBuilder b) throws Exception {
        return mvc.perform(put(URL + "/" + id).contentType(MediaType.APPLICATION_JSON).content(b.buildJson()));
    }

    private long criar(LancamentoBuilder b) throws Exception {
        MvcResult r = enviarPost(b).andExpect(status().isCreated()).andReturn();
        return ((Number) JsonPath.read(r.getResponse().getContentAsString(), "$.id")).longValue();
    }

    private ResultActions resumo() throws Exception {
        return mvc.perform(get(URL + "/resumo"));
    }

    // ------------------------------------------------------------ cenários

    @Test
    @DisplayName("RF-01..RF-05: criar, consultar, editar e excluir com o banco real")
    void deveExecutarCicloCompletoDeUmLancamento() throws Exception {
        MvcResult criado = enviarPost(umaEntrada("3500.00").comDescricao("Salário de dezembro"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.criadoEm").value("2026-12-10T15:00:00Z"))
                .andReturn();
        String location = criado.getResponse().getHeader("Location");
        long id = ((Number) JsonPath.read(criado.getResponse().getContentAsString(), "$.id")).longValue();

        mvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descricao").value("Salário de dezembro"));

        enviarPut(id, umaEntrada("3600.00").comDescricao("Salário corrigido"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.valor").value(3600.00));
        mvc.perform(get(URL + "/" + id)).andExpect(jsonPath("$.descricao").value("Salário corrigido"));

        mvc.perform(delete(URL + "/" + id)).andExpect(status().isNoContent());
        mvc.perform(get(URL + "/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
    }

    @Test
    @DisplayName("RF-06: saldo evolui corretamente ao longo de várias operações")
    void deveAtualizarSaldoAoLongoDasOperacoes() throws Exception {
        criar(umaEntrada("1000.00"));
        resumo().andExpect(jsonPath("$.saldo").value(1000.00));

        long aluguel = criar(umaSaida("400.00"));
        resumo().andExpect(jsonPath("$.saldo").value(600.00));

        criar(umaSaida("0.10").comCategoria(Categoria.ALIMENTACAO).comDescricao("Bala"));
        criar(umaSaida("0.20").comCategoria(Categoria.ALIMENTACAO).comDescricao("Chiclete"));
        resumo().andExpect(jsonPath("$.totalSaidas").value(400.30))
                .andExpect(jsonPath("$.saldo").value(599.70));

        mvc.perform(delete(URL + "/" + aluguel)).andExpect(status().isNoContent());
        resumo().andExpect(jsonPath("$.saldo").value(999.70));
    }

    @Test
    @DisplayName("RN-04: entrada de 100.00, saída de 100.00 aceita e saída de 0.01 recusada")
    void deveRecusarSaida_quandoSaldoFicariaNegativo() throws Exception {
        criar(umaEntrada("100.00"));
        criar(umaSaida("100.00"));

        enviarPost(umaSaida("0.01").comDescricao("Um centavo"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));

        resumo().andExpect(jsonPath("$.saldo").value(0.00));
        mvc.perform(get(URL)).andExpect(jsonPath("$.totalElementos").value(2));
    }

    @Test
    @DisplayName("RN-04: excluir a entrada que sustenta uma saída é recusado e nada muda")
    void deveRecusarExclusaoDeEntrada_quandoSustentaSaidas() throws Exception {
        long entrada = criar(umaEntrada("100.00"));
        criar(umaSaida("60.00"));

        mvc.perform(delete(URL + "/" + entrada))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));

        mvc.perform(get(URL + "/" + entrada)).andExpect(status().isOk());
        resumo().andExpect(jsonPath("$.saldo").value(40.00));
    }

    @Test
    @DisplayName("RN-04: edição que troca o tipo e deixaria saldo negativo é recusada sem alterar o banco")
    void deveManterLancamentoOriginal_quandoEdicaoRecusadaPorSaldo() throws Exception {
        long entrada = criar(umaEntrada("50.00").comDescricao("Freela"));

        enviarPut(entrada, umaSaida("50.00").comDescricao("Freela virou saída"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));

        mvc.perform(get(URL + "/" + entrada))
                .andExpect(jsonPath("$.tipo").value("ENTRADA"))
                .andExpect(jsonPath("$.descricao").value("Freela"));
    }

    @Test
    @DisplayName("RN-05: com Clock fixo, 30 dias pode editar/excluir; 31 dias é LANCAMENTO_FECHADO")
    void deveAplicarJanelaDeEdicao_comClockFixo() throws Exception {
        criar(umaEntrada("1000.00"));
        long trintaDias = criar(umaSaida("10.00").diasAtras(30).comDescricao("Trinta dias"));
        long trintaEUmDias = criar(umaSaida("10.00").diasAtras(31).comDescricao("Trinta e um dias"));

        enviarPut(trintaEUmDias, umaSaida("20.00").diasAtras(1))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("LANCAMENTO_FECHADO"));
        mvc.perform(delete(URL + "/" + trintaEUmDias))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("LANCAMENTO_FECHADO"));

        enviarPut(trintaDias, umaSaida("20.00").diasAtras(30)).andExpect(status().isOk());
        mvc.perform(delete(URL + "/" + trintaDias)).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("RN-03: data de amanhã (pelo Clock fixo) é recusada; hoje é aceito")
    void deveValidarDataContraOClockInjetado() throws Exception {
        enviarPost(umaEntrada("10.00").comData(HOJE.plusDays(1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACAO"))
                .andExpect(jsonPath("$.erros[0].campo").value("data"))
                .andExpect(jsonPath("$.erros[0].mensagem").value("não pode ser futura"));

        enviarPost(umaEntrada("10.00").comData(HOJE)).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("RF-02 / RN-07: filtros e paginação sobre uma massa de dados")
    void deveFiltrarEPaginarSobreMassaDeDados() throws Exception {
        for (int i = 1; i <= 12; i++) {
            criar(umaEntrada("10.00").comDescricao("Entrada " + i).diasAtras(i));
        }
        for (int i = 1; i <= 3; i++) {
            criar(umaSaida("1.00").comDescricao("Saída " + i).diasAtras(i));
        }

        mvc.perform(get(URL).param("page", "1"))
                .andExpect(jsonPath("$.conteudo.length()").value(5))
                .andExpect(jsonPath("$.totalElementos").value(15))
                .andExpect(jsonPath("$.totalPaginas").value(2));

        mvc.perform(get(URL).param("tipo", "ENTRADA")
                        .param("dataInicio", HOJE.minusDays(3).toString())
                        .param("dataFim", HOJE.minusDays(1).toString()))
                .andExpect(jsonPath("$.totalElementos").value(3))
                .andExpect(jsonPath("$.conteudo[*].descricao", contains("Entrada 1", "Entrada 2", "Entrada 3")));
    }

    @Test
    @DisplayName("RN-07: mesma data ordena por id decrescente")
    void deveOrdenarPorIdDecrescente_quandoMesmaData() throws Exception {
        criar(umaEntrada("10.00").comDescricao("Primeiro").diasAtras(2));
        criar(umaEntrada("10.00").comDescricao("Segundo").diasAtras(2));
        criar(umaEntrada("10.00").comDescricao("Mais recente").diasAtras(0));

        mvc.perform(get(URL))
                .andExpect(jsonPath("$.conteudo[*].descricao", contains("Mais recente", "Segundo", "Primeiro")));
    }

    @Test
    @DisplayName("RN-06: resumo do período, categorias em ordem alfabética, ignorando tipo e categoria")
    void deveResumirPeriodoComCategoriasEmOrdem() throws Exception {
        criar(umaEntrada("3500.00").comCategoria(Categoria.SALARIO).diasAtras(5));
        criar(umaSaida("1200.50").comCategoria(Categoria.MORADIA).diasAtras(5));
        criar(umaSaida("30.00").comCategoria(Categoria.ALIMENTACAO).diasAtras(20));

        mvc.perform(get(URL + "/resumo")
                        .param("dataInicio", HOJE.minusDays(10).toString())
                        .param("dataFim", HOJE.toString())
                        .param("tipo", "ENTRADA")
                        .param("categoria", "SALARIO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEntradas").value(3500.00))
                .andExpect(jsonPath("$.totalSaidas").value(1200.50))
                .andExpect(jsonPath("$.saldo").value(2299.50))
                .andExpect(jsonPath("$.porCategoria[*].categoria", contains("MORADIA", "SALARIO")));
    }

    @Test
    @DisplayName("RN-07 / contrato: size=51 e período invertido viram 400 REQUISICAO_INVALIDA")
    void deveRecusarParametrosInvalidos() throws Exception {
        mvc.perform(get(URL).param("size", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA"));
        mvc.perform(get(URL + "/resumo").param("dataInicio", "2026-12-10").param("dataFim", "2026-12-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA"));
    }

    @Test
    @DisplayName("Rota /api/test/reset não existe no perfil padrão (404)")
    void naoDeveExporReset_foraDoPerfilE2e() throws Exception {
        criar(umLancamento());

        mvc.perform(post("/api/test/reset"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
        assertThat(repositorio.count()).isEqualTo(1);
    }
}
