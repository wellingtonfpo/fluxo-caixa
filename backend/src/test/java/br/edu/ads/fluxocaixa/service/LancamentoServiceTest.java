package br.edu.ads.fluxocaixa.service;

import static br.edu.ads.fluxocaixa.support.LancamentoBuilder.umLancamento;
import static br.edu.ads.fluxocaixa.support.LancamentoBuilder.umaEntrada;
import static br.edu.ads.fluxocaixa.support.LancamentoBuilder.umaSaida;
import static br.edu.ads.fluxocaixa.support.RelogioFixo.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.Lancamento;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;
import br.edu.ads.fluxocaixa.dto.ErroResponse.ErroCampo;
import br.edu.ads.fluxocaixa.dto.FiltroLancamentos;
import br.edu.ads.fluxocaixa.dto.ResumoResponse;
import br.edu.ads.fluxocaixa.exception.DadosInvalidosException;
import br.edu.ads.fluxocaixa.exception.LancamentoFechadoException;
import br.edu.ads.fluxocaixa.exception.LancamentoNaoEncontradoException;
import br.edu.ads.fluxocaixa.exception.RequisicaoInvalidaException;
import br.edu.ads.fluxocaixa.exception.SaldoInsuficienteException;
import br.edu.ads.fluxocaixa.repository.LancamentoRepository;
import br.edu.ads.fluxocaixa.repository.TotalPorCategoriaETipo;
import br.edu.ads.fluxocaixa.support.RelogioFixo;

/** T1 – LancamentoService com repositório mockado e Clock fixo (hoje = 10/12/2026). */
@ExtendWith(MockitoExtension.class)
class LancamentoServiceTest {

    @Mock
    private LancamentoRepository repositorio;

    private LancamentoService service;

    @BeforeEach
    void criarService() {
        service = new LancamentoService(repositorio, RelogioFixo.clock());
    }

    private void saldoAtual(String entradas, String saidas) {
        when(repositorio.somarPorTipo(TipoLancamento.ENTRADA)).thenReturn(new BigDecimal(entradas));
        when(repositorio.somarPorTipo(TipoLancamento.SAIDA)).thenReturn(new BigDecimal(saidas));
    }

    private void saveDevolveOArgumento() {
        when(repositorio.save(any(Lancamento.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private void existe(Lancamento l) {
        when(repositorio.findById(l.getId())).thenReturn(Optional.of(l));
    }

    // =================================================================== criar

    @Nested
    @DisplayName("RF-01: criar")
    class Criar {

        @Test
        @DisplayName("RF-01: salva o lançamento com valor em 2 casas e criadoEm vindo do Clock")
        void deveSalvarLancamento_comDadosNormalizadosECriadoEmDoClock() {
            saldoAtual("0", "0");
            saveDevolveOArgumento();
            var req = umaEntrada("10.5").comDescricao("  Venda balcão  ").comCategoria(Categoria.VENDAS).buildRequest();

            service.criar(req);

            var captor = ArgumentCaptor.forClass(Lancamento.class);
            verify(repositorio).save(captor.capture());
            Lancamento salvo = captor.getValue();
            assertThat(salvo.getDescricao()).isEqualTo("Venda balcão");
            assertThat(salvo.getValor()).isEqualTo(new BigDecimal("10.50"));
            assertThat(salvo.getTipo()).isEqualTo(TipoLancamento.ENTRADA);
            assertThat(salvo.getCategoria()).isEqualTo(Categoria.VENDAS);
            assertThat(salvo.getData()).isEqualTo(HOJE);
            assertThat(salvo.getCriadoEm()).isEqualTo(RelogioFixo.INSTANTE);
        }

        @ParameterizedTest(name = "RN-03: aceita data {0}")
        @ValueSource(strings = { "2026-12-10", "2026-12-09", "2000-01-01" })
        void deveAceitarData_quandoHojeOuPassadaAPartirDe2000(String data) {
            saldoAtual("0", "0");
            saveDevolveOArgumento();

            Lancamento salvo = service.criar(umaEntrada("1.00").comData(LocalDate.parse(data)).buildRequest());

            assertThat(salvo.getData()).isEqualTo(LocalDate.parse(data));
        }

        @ParameterizedTest(name = "RN-03: recusa data {0}")
        @CsvSource(delimiter = '|', value = {
                "2026-12-11 | não pode ser futura",
                "2027-01-01 | não pode ser futura",
                "1999-12-31 | não pode ser anterior a 2000-01-01"
        })
        void deveRecusarData_quandoFuturaOuAnteriorA2000(String data, String mensagem) {
            var req = umaEntrada("1.00").comData(LocalDate.parse(data)).buildRequest();

            assertThatThrownBy(() -> service.criar(req))
                    .isInstanceOf(DadosInvalidosException.class)
                    .satisfies(e -> assertThat(((DadosInvalidosException) e).getErros())
                            .extracting(ErroCampo::campo, ErroCampo::mensagem).containsExactly(tuple("data", mensagem)));
            verify(repositorio, never()).save(any());
        }

        @Test
        @DisplayName("RN-04: saída que deixa o saldo exatamente em zero é permitida")
        void deveAceitarSaida_quandoSaldoTerminaEmZero() {
            saldoAtual("100.00", "0");
            saveDevolveOArgumento();

            Lancamento salvo = service.criar(umaSaida("100.00").buildRequest());

            assertThat(salvo.getTipo()).isEqualTo(TipoLancamento.SAIDA);
            verify(repositorio).save(any(Lancamento.class));
        }

        @Test
        @DisplayName("RN-04: saída que deixaria o saldo em -0.01 é recusada")
        void deveRecusarSaida_quandoSaldoFicariaNegativo() {
            saldoAtual("100.00", "0");

            assertThatThrownBy(() -> service.criar(umaSaida("100.01").buildRequest()))
                    .isInstanceOf(SaldoInsuficienteException.class);
            verify(repositorio, never()).save(any());
        }

        @Test
        @DisplayName("RN-04: entrada é sempre aceita, mesmo com saldo zerado")
        void deveAceitarEntrada_quandoSaldoZero() {
            saldoAtual("0", "0");
            saveDevolveOArgumento();

            Lancamento salvo = service.criar(umaEntrada("0.01").buildRequest());

            assertThat(salvo.efeitoNoSaldo()).isEqualByComparingTo("0.01");
        }

        @Test
        @DisplayName("Ordem das verificações: data futura (RN-03) vem antes do saldo (RN-04)")
        void deveRecusarPelaData_quandoDataFuturaESaldoInsuficiente() {
            var req = umaSaida("999.00").comData(HOJE.plusDays(1)).buildRequest();

            assertThatThrownBy(() -> service.criar(req)).isInstanceOf(DadosInvalidosException.class);
            verify(repositorio, never()).save(any());
        }
    }

    // =================================================================== buscar

    @Nested
    @DisplayName("RF-03: buscar")
    class Buscar {

        @Test
        void deveDevolverLancamento_quandoIdExiste() {
            Lancamento l = umaEntrada("10.00").comId(1L).build();
            existe(l);

            assertThat(service.buscar(1L)).isSameAs(l);
        }

        @Test
        void deveLancarNaoEncontrado_quandoIdNaoExiste() {
            when(repositorio.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.buscar(99L))
                    .isInstanceOf(LancamentoNaoEncontradoException.class)
                    .hasMessageContaining("99");
        }
    }

    // =================================================================== atualizar

    @Nested
    @DisplayName("RF-04: atualizar")
    class Atualizar {

        @Test
        @DisplayName("RF-04: atualiza os campos e preserva id e criadoEm")
        void deveAtualizarCampos_quandoLancamentoAberto() {
            Lancamento l = umaEntrada("100.00").comId(1L).diasAtras(5).build();
            existe(l);
            saldoAtual("100.00", "0");
            saveDevolveOArgumento();
            var req = umaEntrada("80.00").comDescricao("Salário ajustado").comData(HOJE.minusDays(2)).buildRequest();

            service.atualizar(1L, req);

            var captor = ArgumentCaptor.forClass(Lancamento.class);
            verify(repositorio).save(captor.capture());
            assertThat(captor.getValue().getId()).isEqualTo(1L);
            assertThat(captor.getValue().getDescricao()).isEqualTo("Salário ajustado");
            assertThat(captor.getValue().getValor()).isEqualTo(new BigDecimal("80.00"));
            assertThat(captor.getValue().getData()).isEqualTo(HOJE.minusDays(2));
            assertThat(captor.getValue().getCriadoEm()).isEqualTo(RelogioFixo.INSTANTE);
        }

        @Test
        void deveLancarNaoEncontrado_quandoIdNaoExiste() {
            when(repositorio.findById(42L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.atualizar(42L, umaEntrada("1.00").buildRequest()))
                    .isInstanceOf(LancamentoNaoEncontradoException.class);
            verify(repositorio, never()).save(any());
        }

        @ParameterizedTest(name = "RN-05: lançamento de {0} dias atrás pode ser editado")
        @ValueSource(ints = { 0, 1, 29, 30 })
        void devePermitirEdicao_quandoAteTrintaDias(int dias) {
            Lancamento l = umaEntrada("10.00").comId(1L).diasAtras(dias).build();
            existe(l);
            saldoAtual("10.00", "0");
            saveDevolveOArgumento();

            Lancamento atualizado = service.atualizar(1L, umaEntrada("20.00").diasAtras(dias).buildRequest());

            assertThat(atualizado.getValor()).isEqualByComparingTo("20.00");
        }

        @ParameterizedTest(name = "RN-05: lançamento de {0} dias atrás está fechado")
        @ValueSource(ints = { 31, 32, 365 })
        void deveRecusarEdicao_quandoMaisDeTrintaDias(int dias) {
            Lancamento l = umaEntrada("10.00").comId(1L).diasAtras(dias).build();
            existe(l);

            assertThatThrownBy(() -> service.atualizar(1L, umaEntrada("20.00").buildRequest()))
                    .isInstanceOf(LancamentoFechadoException.class)
                    .hasMessageContaining("30 dias");
            verify(repositorio, never()).save(any());
        }

        @Test
        @DisplayName("RN-05: a janela vale para o lançamento existente; a nova data só precisa respeitar RN-03")
        void devePermitirMoverParaDataAntiga_quandoLancamentoExistenteEstaAberto() {
            Lancamento l = umaEntrada("10.00").comId(1L).diasAtras(1).build();
            existe(l);
            saldoAtual("10.00", "0");
            saveDevolveOArgumento();

            Lancamento atualizado = service.atualizar(1L, umaEntrada("10.00").comData(LocalDate.of(2001, 1, 1)).buildRequest());

            assertThat(atualizado.getData()).isEqualTo(LocalDate.of(2001, 1, 1));
        }

        @Test
        @DisplayName("Ordem das verificações: LANCAMENTO_FECHADO vem antes da data futura")
        void deveRecusarComoFechado_quandoFechadoEDataNovaFutura() {
            Lancamento l = umaEntrada("10.00").comId(1L).diasAtras(31).build();
            existe(l);

            assertThatThrownBy(() -> service.atualizar(1L, umaEntrada("10.00").comData(HOJE.plusDays(1)).buildRequest()))
                    .isInstanceOf(LancamentoFechadoException.class);
        }

        @Test
        @DisplayName("RN-03 na edição: nova data futura é recusada")
        void deveRecusarEdicao_quandoNovaDataFutura() {
            Lancamento l = umaEntrada("10.00").comId(1L).build();
            existe(l);

            assertThatThrownBy(() -> service.atualizar(1L, umaEntrada("10.00").comData(HOJE.plusDays(1)).buildRequest()))
                    .isInstanceOf(DadosInvalidosException.class);
            verify(repositorio, never()).save(any());
        }

        @Test
        @DisplayName("RN-04: edição que troca ENTRADA por SAÍDA e deixaria o saldo negativo é recusada")
        void deveRecusarEdicao_quandoTrocaDeTipoDeixaSaldoNegativo() {
            // saldo 50 = entradas 150 (esta de 50 + outra de 100) - saídas 100
            Lancamento l = umaEntrada("50.00").comId(1L).build();
            existe(l);
            saldoAtual("150.00", "100.00");

            assertThatThrownBy(() -> service.atualizar(1L, umaSaida("0.01").buildRequest()))
                    .isInstanceOf(SaldoInsuficienteException.class);
            verify(repositorio, never()).save(any());
        }

        @Test
        @DisplayName("RN-04: edição que aumenta a saída e deixa o saldo exatamente em zero é permitida")
        void devePermitirEdicao_quandoSaldoTerminaEmZero() {
            // saldo 50 = entradas 150 - saídas 100 (esta saída de 100)
            Lancamento l = umaSaida("100.00").comId(1L).build();
            existe(l);
            saldoAtual("150.00", "100.00");
            saveDevolveOArgumento();

            Lancamento atualizado = service.atualizar(1L, umaSaida("150.00").buildRequest());

            assertThat(atualizado.getValor()).isEqualByComparingTo("150.00");
        }

        @Test
        @DisplayName("RN-04: edição que aumenta a saída e deixaria o saldo em -0.01 é recusada")
        void deveRecusarEdicao_quandoSaldoFicariaEmMenosUmCentavo() {
            Lancamento l = umaSaida("100.00").comId(1L).build();
            existe(l);
            saldoAtual("150.00", "100.00");

            assertThatThrownBy(() -> service.atualizar(1L, umaSaida("150.01").buildRequest()))
                    .isInstanceOf(SaldoInsuficienteException.class);
            verify(repositorio, never()).save(any());
        }
    }

    // =================================================================== excluir

    @Nested
    @DisplayName("RF-05: excluir")
    class Excluir {

        @Test
        void deveExcluir_quandoSaidaAberta() {
            Lancamento l = umaSaida("30.00").comId(3L).build();
            existe(l);
            saldoAtual("100.00", "30.00");

            service.excluir(3L);

            verify(repositorio).delete(l);
        }

        @Test
        @DisplayName("RN-04: excluir a entrada que sustenta as saídas é recusado")
        void deveRecusarExclusao_quandoEntradaSustentaSaidas() {
            Lancamento entrada = umaEntrada("100.00").comId(1L).build();
            existe(entrada);
            saldoAtual("100.00", "60.00");

            assertThatThrownBy(() -> service.excluir(1L)).isInstanceOf(SaldoInsuficienteException.class);
            verify(repositorio, never()).delete(any(Lancamento.class));
        }

        @Test
        @DisplayName("RN-04: excluir entrada que zera o saldo é permitido")
        void devePermitirExclusao_quandoSaldoTerminaEmZero() {
            Lancamento entrada = umaEntrada("40.00").comId(1L).build();
            existe(entrada);
            saldoAtual("100.00", "60.00");

            service.excluir(1L);

            verify(repositorio).delete(entrada);
        }

        @Test
        @DisplayName("RN-05: exclusão de lançamento com 31 dias é recusada")
        void deveRecusarExclusao_quandoLancamentoFechado() {
            Lancamento l = umaSaida("10.00").comId(1L).diasAtras(31).build();
            existe(l);

            assertThatThrownBy(() -> service.excluir(1L)).isInstanceOf(LancamentoFechadoException.class);
            verify(repositorio, never()).delete(any(Lancamento.class));
        }

        @Test
        @DisplayName("RN-05: exclusão de lançamento com exatamente 30 dias é permitida")
        void devePermitirExclusao_quandoExatamenteTrintaDias() {
            Lancamento l = umaSaida("10.00").comId(1L).diasAtras(30).build();
            existe(l);
            saldoAtual("100.00", "10.00");

            service.excluir(1L);

            verify(repositorio).delete(l);
        }

        @Test
        void deveLancarNaoEncontrado_quandoExcluirIdInexistente() {
            when(repositorio.findById(5L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.excluir(5L)).isInstanceOf(LancamentoNaoEncontradoException.class);
            verify(repositorio, never()).delete(any(Lancamento.class));
        }
    }

    // =================================================================== listar

    @Nested
    @DisplayName("RF-02 / RN-07: listar")
    class Listar {

        private ArgumentCaptor<Pageable> paginaSolicitada() {
            var captor = ArgumentCaptor.forClass(Pageable.class);
            verify(repositorio).findAll(ArgumentMatchers.<Specification<Lancamento>>any(), captor.capture());
            return captor;
        }

        private void findAllDevolveVazio() {
            when(repositorio.findAll(ArgumentMatchers.<Specification<Lancamento>>any(), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of()));
        }

        @Test
        @DisplayName("RN-07: sem parâmetros usa página 0, tamanho 10 e ordem data desc, id desc")
        void deveUsarPaginacaoPadraoEOrdenacao_quandoSemParametros() {
            findAllDevolveVazio();

            service.listar(FiltroLancamentos.vazio(), null, null);

            Pageable p = paginaSolicitada().getValue();
            assertThat(p.getPageNumber()).isZero();
            assertThat(p.getPageSize()).isEqualTo(10);
            assertThat(p.getSort()).isEqualTo(Sort.by(Sort.Order.desc("data"), Sort.Order.desc("id")));
        }

        @ParameterizedTest(name = "RN-07: aceita size={0}")
        @ValueSource(ints = { 1, 50 })
        void deveAceitarTamanho_quandoEntre1e50(int tamanho) {
            findAllDevolveVazio();

            service.listar(FiltroLancamentos.vazio(), 2, tamanho);

            Pageable p = paginaSolicitada().getValue();
            assertThat(p.getPageNumber()).isEqualTo(2);
            assertThat(p.getPageSize()).isEqualTo(tamanho);
        }

        @ParameterizedTest(name = "recusa page={0}, size={1}")
        @CsvSource({ "-1, 10", "0, 0", "0, 51" })
        void deveRecusarPaginacao_quandoForaDosLimites(int pagina, int tamanho) {
            assertThatThrownBy(() -> service.listar(FiltroLancamentos.vazio(), pagina, tamanho))
                    .isInstanceOf(RequisicaoInvalidaException.class);
        }

        @Test
        void deveRecusarListagem_quandoDataInicioPosteriorADataFim() {
            var filtro = new FiltroLancamentos(null, null, HOJE, HOJE.minusDays(1));

            assertThatThrownBy(() -> service.listar(filtro, 0, 10))
                    .isInstanceOf(RequisicaoInvalidaException.class)
                    .hasMessageContaining("dataInicio");
        }
    }

    // =================================================================== resumo

    @Nested
    @DisplayName("RF-06 / RN-06: resumo")
    class Resumo {

        private TotalPorCategoriaETipo linha(Categoria c, TipoLancamento t, String total) {
            return new TotalPorCategoriaETipo(c, t, new BigDecimal(total));
        }

        @Test
        @DisplayName("RF-06: soma com BigDecimal sem erro de arredondamento (0.10 + 0.20 = 0.30)")
        void deveSomarSemErroDeArredondamento() {
            when(repositorio.totaisPorCategoriaETipo(null, null)).thenReturn(List.of(
                    linha(Categoria.ALIMENTACAO, TipoLancamento.ENTRADA, "0.10"),
                    linha(Categoria.VENDAS, TipoLancamento.ENTRADA, "0.20")));

            ResumoResponse r = service.resumo(null, null);

            assertThat(r.totalEntradas()).isEqualTo(new BigDecimal("0.30"));
            assertThat(r.saldo()).isEqualTo(new BigDecimal("0.30"));
        }

        @Test
        @DisplayName("RN-06: categorias em ordem alfabética, com entradas e saídas juntas")
        void deveListarCategoriasEmOrdemAlfabetica_comEntradasESaidas() {
            when(repositorio.totaisPorCategoriaETipo(null, null)).thenReturn(List.of(
                    linha(Categoria.SALARIO, TipoLancamento.ENTRADA, "3500.00"),
                    linha(Categoria.MORADIA, TipoLancamento.SAIDA, "1200.50"),
                    linha(Categoria.VENDAS, TipoLancamento.SAIDA, "10.00"),
                    linha(Categoria.VENDAS, TipoLancamento.ENTRADA, "50.00"),
                    linha(Categoria.ALIMENTACAO, TipoLancamento.SAIDA, "20.00")));

            ResumoResponse r = service.resumo(null, null);

            assertThat(r.porCategoria())
                    .extracting(ResumoResponse.TotalCategoria::categoria,
                            t -> t.totalEntradas().toPlainString(), t -> t.totalSaidas().toPlainString())
                    .containsExactly(
                            tuple(Categoria.ALIMENTACAO, "0.00", "20.00"),
                            tuple(Categoria.MORADIA, "0.00", "1200.50"),
                            tuple(Categoria.SALARIO, "3500.00", "0.00"),
                            tuple(Categoria.VENDAS, "50.00", "10.00"));
            assertThat(r.totalEntradas()).isEqualTo(new BigDecimal("3550.00"));
            assertThat(r.totalSaidas()).isEqualTo(new BigDecimal("1230.50"));
            assertThat(r.saldo()).isEqualTo(new BigDecimal("2319.50"));
        }

        @Test
        @DisplayName("RN-06: sem movimento, totais 0.00 e lista vazia")
        void deveDevolverZeros_quandoNaoHaLancamentos() {
            var inicio = HOJE.minusDays(10);
            when(repositorio.totaisPorCategoriaETipo(inicio, HOJE)).thenReturn(List.of());

            ResumoResponse r = service.resumo(inicio, HOJE);

            assertThat(r.totalEntradas()).isEqualTo(new BigDecimal("0.00"));
            assertThat(r.totalSaidas()).isEqualTo(new BigDecimal("0.00"));
            assertThat(r.saldo()).isEqualTo(new BigDecimal("0.00"));
            assertThat(r.porCategoria()).isEmpty();
        }

        @Test
        @DisplayName("RF-06: saldo do período pode ser negativo (só o saldo total é protegido)")
        void devePermitirSaldoNegativo_noResumoDoPeriodo() {
            when(repositorio.totaisPorCategoriaETipo(HOJE, HOJE)).thenReturn(List.of(
                    linha(Categoria.LAZER, TipoLancamento.SAIDA, "75.00")));

            ResumoResponse r = service.resumo(HOJE, HOJE);

            assertThat(r.saldo()).isEqualTo(new BigDecimal("-75.00"));
        }

        @Test
        void deveRecusarResumo_quandoPeriodoInvertido() {
            assertThatThrownBy(() -> service.resumo(HOJE, HOJE.minusDays(1)))
                    .isInstanceOf(RequisicaoInvalidaException.class);
        }
    }

    @Test
    @DisplayName("RN-01: o serviço salva a descrição já aparada pelo record")
    void deveSalvarDescricaoAparada() {
        saldoAtual("0", "0");
        saveDevolveOArgumento();

        Lancamento salvo = service.criar(umLancamento().comDescricao("   Freela   ").buildRequest());

        assertThat(salvo.getDescricao()).isEqualTo("Freela");
    }
}
