package br.edu.ads.fluxocaixa.service;

import static br.edu.ads.fluxocaixa.support.LancamentoMother.lancamento;
import static br.edu.ads.fluxocaixa.support.LancamentoMother.request;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.Lancamento;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;
import br.edu.ads.fluxocaixa.dto.ErroResponse.ErroCampo;
import br.edu.ads.fluxocaixa.dto.FiltroLancamentos;
import br.edu.ads.fluxocaixa.dto.LancamentoRequest;
import br.edu.ads.fluxocaixa.dto.ResumoResponse;
import br.edu.ads.fluxocaixa.dto.ResumoResponse.TotalCategoria;
import br.edu.ads.fluxocaixa.exception.DadosInvalidosException;
import br.edu.ads.fluxocaixa.exception.LancamentoFechadoException;
import br.edu.ads.fluxocaixa.exception.LancamentoNaoEncontradoException;
import br.edu.ads.fluxocaixa.exception.RequisicaoInvalidaException;
import br.edu.ads.fluxocaixa.exception.SaldoInsuficienteException;
import br.edu.ads.fluxocaixa.repository.LancamentoRepository;
import br.edu.ads.fluxocaixa.repository.TotalPorCategoriaETipo;

/** T1: LancamentoService sem Spring, com repositório mockado e Clock fixo (hoje = 2026-12-10 em São Paulo). */
@ExtendWith(MockitoExtension.class)
class LancamentoServiceTest {

    private static final Instant AGORA = Instant.parse("2026-12-10T15:00:00Z");
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 10);
    private static final Long ID = 1L;

    @Mock
    private LancamentoRepository repositorio;

    private LancamentoService servico;

    @BeforeEach
    void criarServico() {
        servico = new LancamentoService(repositorio, Clock.fixed(AGORA, ZoneId.of("America/Sao_Paulo")));
    }

    private void saldoAtual(String entradas, String saidas) {
        when(repositorio.somarPorTipo(TipoLancamento.ENTRADA)).thenReturn(new BigDecimal(entradas));
        when(repositorio.somarPorTipo(TipoLancamento.SAIDA)).thenReturn(new BigDecimal(saidas));
    }

    private void saveDevolveOArgumento() {
        when(repositorio.save(any(Lancamento.class))).thenAnswer(chamada -> chamada.getArgument(0));
    }

    private Lancamento existente(TipoLancamento tipo, String valor, LocalDate data) {
        Lancamento lancamento = lancamento(tipo, valor, data);
        when(repositorio.findById(ID)).thenReturn(Optional.of(lancamento));
        return lancamento;
    }

    private void idInexistente() {
        when(repositorio.findById(ID)).thenReturn(Optional.empty());
    }

    private Lancamento capturarSalvo() {
        ArgumentCaptor<Lancamento> captor = ArgumentCaptor.forClass(Lancamento.class);
        verify(repositorio).save(captor.capture());
        return captor.getValue();
    }

    @Nested
    @DisplayName("criar")
    class Criar {

        @Test
        @DisplayName("RF-01/RN-01: salva descrição aparada, valor com 2 casas e criadoEm vindo do Clock")
        void deveSalvarLancamentoNormalizado_quandoDadosSaoValidos() {
            saldoAtual("0", "0");
            saveDevolveOArgumento();
            var dados = new LancamentoRequest("  Mercado  ", new BigDecimal("10"), TipoLancamento.ENTRADA,
                    Categoria.ALIMENTACAO, HOJE);

            servico.criar(dados);

            Lancamento salvo = capturarSalvo();
            assertThat(salvo.getDescricao()).isEqualTo("Mercado");
            assertThat(salvo.getValor()).isEqualTo(new BigDecimal("10.00"));
            assertThat(salvo.getTipo()).isEqualTo(TipoLancamento.ENTRADA);
            assertThat(salvo.getCategoria()).isEqualTo(Categoria.ALIMENTACAO);
            assertThat(salvo.getData()).isEqualTo(HOJE);
            assertThat(salvo.getCriadoEm()).isEqualTo(AGORA);
        }

        @ParameterizedTest(name = "data {0} é aceita")
        @ValueSource(strings = { "2026-12-10", "2026-12-09", "2000-01-01" })
        @DisplayName("RN-03: hoje, ontem e 2000-01-01 são datas válidas")
        void deveAceitarData_quandoDentroDoIntervalo(String data) {
            saldoAtual("0", "0");
            saveDevolveOArgumento();

            servico.criar(request(TipoLancamento.ENTRADA, "10.00", LocalDate.parse(data)));

            assertThat(capturarSalvo().getData()).isEqualTo(LocalDate.parse(data));
        }

        @ParameterizedTest(name = "data {0} é recusada")
        @ValueSource(strings = { "2026-12-11", "1999-12-31" })
        @DisplayName("RN-03: amanhã e 1999-12-31 são recusadas e nada é salvo")
        void deveRecusarData_quandoFuturaOuAnteriorA2000(String data) {
            var dados = request(TipoLancamento.ENTRADA, "10.00", LocalDate.parse(data));

            assertThatThrownBy(() -> servico.criar(dados))
                    .isInstanceOfSatisfying(DadosInvalidosException.class,
                            ex -> assertThat(ex.getErros()).extracting(ErroCampo::campo).containsExactly("data"));

            verify(repositorio, never()).save(any());
        }

        @Test
        @DisplayName("RN-03: 'hoje' vem do fuso de São Paulo, não do UTC (23h30 em SP já é o dia seguinte em UTC)")
        void deveUsarFusoDeSaoPaulo_paraCalcularHoje() {
            var noiteEmSaoPaulo = Instant.parse("2026-12-11T02:30:00Z"); // 23h30 de 10/12 em São Paulo
            servico = new LancamentoService(repositorio, Clock.fixed(noiteEmSaoPaulo, ZoneId.of("America/Sao_Paulo")));
            var dados = request(TipoLancamento.ENTRADA, "10.00", LocalDate.of(2026, 12, 11));

            assertThatThrownBy(() -> servico.criar(dados)).isInstanceOf(DadosInvalidosException.class);

            verify(repositorio, never()).save(any());
        }

        @Test
        @DisplayName("RN-04: saída que deixa o saldo exatamente em zero é permitida")
        void deveAceitarSaida_quandoSaldoTerminaEmZero() {
            saldoAtual("100.00", "0");
            saveDevolveOArgumento();

            servico.criar(request(TipoLancamento.SAIDA, "100.00", HOJE));

            assertThat(capturarSalvo().efeitoNoSaldo()).isEqualByComparingTo("-100.00");
        }

        @Test
        @DisplayName("RN-04: saída que deixaria o saldo em -0.01 é recusada")
        void deveRecusarSaida_quandoSaldoFicariaNegativo() {
            saldoAtual("100.00", "0");
            var dados = request(TipoLancamento.SAIDA, "100.01", HOJE);

            assertThatThrownBy(() -> servico.criar(dados)).isInstanceOf(SaldoInsuficienteException.class);

            verify(repositorio, never()).save(any());
        }

        @Test
        @DisplayName("Ordem das verificações: data (RN-03) vence saldo (RN-04) no POST")
        void deveReportarData_quandoDataFuturaESaldoInsuficiente() {
            var dados = request(TipoLancamento.SAIDA, "999.00", HOJE.plusDays(1));

            assertThatThrownBy(() -> servico.criar(dados)).isInstanceOf(DadosInvalidosException.class);

            verify(repositorio, never()).save(any());
        }
    }

    @Nested
    @DisplayName("buscar")
    class Buscar {

        @Test
        @DisplayName("RF-03: devolve o lançamento quando o id existe")
        void deveBuscarLancamento_quandoIdExiste() {
            Lancamento lancamento = existente(TipoLancamento.ENTRADA, "10.00", HOJE);

            assertThat(servico.buscar(ID)).isSameAs(lancamento);
        }

        @Test
        @DisplayName("RF-03: id inexistente lança LancamentoNaoEncontradoException")
        void deveLancarNaoEncontrado_quandoIdNaoExiste() {
            idInexistente();

            assertThatThrownBy(() -> servico.buscar(ID)).isInstanceOf(LancamentoNaoEncontradoException.class);
        }
    }

    @Nested
    @DisplayName("atualizar")
    class Atualizar {

        @Test
        @DisplayName("RF-04: atualiza os campos e salva o lançamento alterado")
        void deveAtualizarLancamento_quandoDadosSaoValidos() {
            existente(TipoLancamento.ENTRADA, "100.00", HOJE.minusDays(5));
            saldoAtual("100.00", "0");
            saveDevolveOArgumento();

            servico.atualizar(ID, request("Descrição nova", TipoLancamento.ENTRADA, Categoria.VENDAS, "150.00", HOJE));

            Lancamento salvo = capturarSalvo();
            assertThat(salvo.getDescricao()).isEqualTo("Descrição nova");
            assertThat(salvo.getValor()).isEqualTo(new BigDecimal("150.00"));
            assertThat(salvo.getCategoria()).isEqualTo(Categoria.VENDAS);
            assertThat(salvo.getData()).isEqualTo(HOJE);
        }

        @Test
        @DisplayName("RF-04: id inexistente lança LancamentoNaoEncontradoException e não salva")
        void deveLancarNaoEncontrado_aoAtualizarIdInexistente() {
            idInexistente();
            var dados = request(TipoLancamento.ENTRADA, "10.00", HOJE);

            assertThatThrownBy(() -> servico.atualizar(ID, dados)).isInstanceOf(LancamentoNaoEncontradoException.class);

            verify(repositorio, never()).save(any());
        }

        @Test
        @DisplayName("RN-04: edição que troca ENTRADA por SAIDA e terminaria em -0.01 é recusada")
        void deveRecusarEdicao_quandoTrocaDeTipoDeixaSaldoNegativo() {
            existente(TipoLancamento.ENTRADA, "100.00", HOJE);
            saldoAtual("200.00", "0");
            var dados = request(TipoLancamento.SAIDA, "100.01", HOJE);

            assertThatThrownBy(() -> servico.atualizar(ID, dados)).isInstanceOf(SaldoInsuficienteException.class);

            verify(repositorio, never()).save(any());
        }

        @Test
        @DisplayName("RN-04: edição que troca ENTRADA por SAIDA e termina exatamente em zero é permitida")
        void deveAceitarEdicao_quandoTrocaDeTipoTerminaEmZero() {
            existente(TipoLancamento.ENTRADA, "100.00", HOJE);
            saldoAtual("200.00", "0");
            saveDevolveOArgumento();

            servico.atualizar(ID, request(TipoLancamento.SAIDA, "100.00", HOJE));

            assertThat(capturarSalvo().getTipo()).isEqualTo(TipoLancamento.SAIDA);
        }

        @Test
        @DisplayName("RN-04: reduzir uma entrada que sustenta saídas e deixaria o saldo negativo é recusado")
        void deveRecusarEdicao_quandoReducaoDeEntradaDeixaSaldoNegativo() {
            existente(TipoLancamento.ENTRADA, "100.00", HOJE);
            saldoAtual("100.00", "60.00");
            var dados = request(TipoLancamento.ENTRADA, "59.99", HOJE);

            assertThatThrownBy(() -> servico.atualizar(ID, dados)).isInstanceOf(SaldoInsuficienteException.class);

            verify(repositorio, never()).save(any());
        }

        @Test
        @DisplayName("RN-05: lançamento com exatamente 30 dias pode ser editado")
        void deveAtualizar_quandoLancamentoTem30Dias() {
            existente(TipoLancamento.ENTRADA, "100.00", HOJE.minusDays(30));
            saldoAtual("100.00", "0");
            saveDevolveOArgumento();

            servico.atualizar(ID, request(TipoLancamento.ENTRADA, "120.00", HOJE.minusDays(30)));

            assertThat(capturarSalvo().getValor()).isEqualTo(new BigDecimal("120.00"));
        }

        @Test
        @DisplayName("RN-05: lançamento com 31 dias é fechado para edição")
        void deveRecusarAtualizacao_quandoLancamentoTem31Dias() {
            existente(TipoLancamento.ENTRADA, "100.00", HOJE.minusDays(31));
            var dados = request(TipoLancamento.ENTRADA, "120.00", HOJE);

            assertThatThrownBy(() -> servico.atualizar(ID, dados)).isInstanceOf(LancamentoFechadoException.class);

            verify(repositorio, never()).save(any());
        }

        @Test
        @DisplayName("RN-05: a nova data de uma edição só precisa respeitar RN-03 (pode ter mais de 30 dias)")
        void deveAceitarNovaDataAntiga_naEdicaoDeLancamentoAberto() {
            existente(TipoLancamento.ENTRADA, "100.00", HOJE.minusDays(5));
            saldoAtual("100.00", "0");
            saveDevolveOArgumento();

            servico.atualizar(ID, request(TipoLancamento.ENTRADA, "100.00", HOJE.minusDays(100)));

            assertThat(capturarSalvo().getData()).isEqualTo(HOJE.minusDays(100));
        }

        @Test
        @DisplayName("RN-03: edição com data futura é recusada")
        void deveRecusarAtualizacao_quandoNovaDataEhFutura() {
            existente(TipoLancamento.ENTRADA, "100.00", HOJE);
            var dados = request(TipoLancamento.ENTRADA, "100.00", HOJE.plusDays(1));

            assertThatThrownBy(() -> servico.atualizar(ID, dados)).isInstanceOf(DadosInvalidosException.class);

            verify(repositorio, never()).save(any());
        }

        @Test
        @DisplayName("Ordem das verificações: janela (RN-05) vence data (RN-03) no PUT")
        void deveReportarLancamentoFechado_quandoTambemHaDataFutura() {
            existente(TipoLancamento.ENTRADA, "100.00", HOJE.minusDays(31));
            var dados = request(TipoLancamento.ENTRADA, "100.00", HOJE.plusDays(1));

            assertThatThrownBy(() -> servico.atualizar(ID, dados)).isInstanceOf(LancamentoFechadoException.class);
        }
    }

    @Nested
    @DisplayName("excluir")
    class Excluir {

        @Test
        @DisplayName("RF-05: exclui o lançamento quando o saldo continua não negativo")
        void deveExcluirLancamento_quandoSaldoContinuaPositivo() {
            Lancamento saida = existente(TipoLancamento.SAIDA, "40.00", HOJE);
            saldoAtual("100.00", "40.00");

            servico.excluir(ID);

            verify(repositorio).delete(saida);
        }

        @Test
        @DisplayName("RN-04: excluir a única entrada, com saldo terminando exatamente em zero, é permitido")
        void deveExcluirEntrada_quandoSaldoTerminaEmZero() {
            Lancamento entrada = existente(TipoLancamento.ENTRADA, "100.00", HOJE);
            saldoAtual("100.00", "0");

            servico.excluir(ID);

            verify(repositorio).delete(entrada);
        }

        @Test
        @DisplayName("RN-04: excluir entrada que sustenta saídas é recusado")
        void deveRecusarExclusao_quandoEntradaSustentaSaidas() {
            existente(TipoLancamento.ENTRADA, "100.00", HOJE);
            saldoAtual("100.00", "60.00");

            assertThatThrownBy(() -> servico.excluir(ID)).isInstanceOf(SaldoInsuficienteException.class);

            verify(repositorio, never()).delete(any(Lancamento.class));
        }

        @Test
        @DisplayName("RN-05: lançamento com exatamente 30 dias pode ser excluído")
        void deveExcluir_quandoLancamentoTem30Dias() {
            Lancamento saida = existente(TipoLancamento.SAIDA, "10.00", HOJE.minusDays(30));
            saldoAtual("100.00", "10.00");

            servico.excluir(ID);

            verify(repositorio).delete(saida);
        }

        @Test
        @DisplayName("RN-05: lançamento com 31 dias é fechado para exclusão")
        void deveRecusarExclusao_quandoLancamentoTem31Dias() {
            existente(TipoLancamento.SAIDA, "10.00", HOJE.minusDays(31));

            assertThatThrownBy(() -> servico.excluir(ID)).isInstanceOf(LancamentoFechadoException.class);

            verify(repositorio, never()).delete(any(Lancamento.class));
        }

        @Test
        @DisplayName("RF-05: id inexistente lança LancamentoNaoEncontradoException")
        void deveLancarNaoEncontrado_aoExcluirIdInexistente() {
            idInexistente();

            assertThatThrownBy(() -> servico.excluir(ID)).isInstanceOf(LancamentoNaoEncontradoException.class);

            verify(repositorio, never()).delete(any(Lancamento.class));
        }
    }

    @Nested
    @DisplayName("listar")
    class Listar {

        private Pageable capturarPagina() {
            ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
            verify(repositorio).findAll(ArgumentMatchers.<Specification<Lancamento>>any(), captor.capture());
            return captor.getValue();
        }

        private void consultaDevolvePaginaVazia() {
            when(repositorio.findAll(ArgumentMatchers.<Specification<Lancamento>>any(), any(Pageable.class)))
                    .thenReturn(Page.empty());
        }

        @Test
        @DisplayName("RN-07: página padrão 0, tamanho 10 e ordenação por data e id decrescentes")
        void deveUsarPaginaETamanhoPadrao_comOrdenacaoDecrescente() {
            consultaDevolvePaginaVazia();

            servico.listar(FiltroLancamentos.vazio(), null, null);

            Pageable pagina = capturarPagina();
            assertThat(pagina.getPageNumber()).isZero();
            assertThat(pagina.getPageSize()).isEqualTo(10);
            assertThat(pagina.getSort()).containsExactly(Sort.Order.desc("data"), Sort.Order.desc("id"));
        }

        @ParameterizedTest(name = "size {0} é aceito")
        @ValueSource(ints = { 1, 50 })
        @DisplayName("RN-07: tamanhos 1 e 50 são aceitos")
        void deveAceitarTamanho_nosLimites(int tamanho) {
            consultaDevolvePaginaVazia();

            servico.listar(FiltroLancamentos.vazio(), 0, tamanho);

            assertThat(capturarPagina().getPageSize()).isEqualTo(tamanho);
        }

        @ParameterizedTest(name = "size {0} é recusado")
        @ValueSource(ints = { -1, 0, 51 })
        @DisplayName("RN-07: tamanhos 0, negativo e 51 são recusados sem consultar o banco")
        void deveRecusarTamanho_foraDoIntervalo(int tamanho) {
            assertThatThrownBy(() -> servico.listar(FiltroLancamentos.vazio(), 0, tamanho))
                    .isInstanceOf(RequisicaoInvalidaException.class);

            verifyNoInteractions(repositorio);
        }

        @Test
        @DisplayName("RF-02: page negativo é recusado")
        void deveRecusarPaginaNegativa() {
            assertThatThrownBy(() -> servico.listar(FiltroLancamentos.vazio(), -1, 10))
                    .isInstanceOf(RequisicaoInvalidaException.class);

            verifyNoInteractions(repositorio);
        }

        @Test
        @DisplayName("RF-02: dataInicio posterior a dataFim é recusada")
        void deveRecusarPeriodo_quandoInicioPosteriorAoFim() {
            var filtro = new FiltroLancamentos(null, null, HOJE, HOJE.minusDays(1));

            assertThatThrownBy(() -> servico.listar(filtro, 0, 10)).isInstanceOf(RequisicaoInvalidaException.class);

            verifyNoInteractions(repositorio);
        }
    }

    @Nested
    @DisplayName("resumo")
    class Resumo {

        private TotalPorCategoriaETipo total(Categoria categoria, TipoLancamento tipo, String valor) {
            return new TotalPorCategoriaETipo(categoria, tipo, new BigDecimal(valor));
        }

        @Test
        @DisplayName("RN-06: soma BigDecimal sem erro de arredondamento (0.10 + 0.20 = 0.30)")
        void deveSomarSemErroDeArredondamento() {
            when(repositorio.totaisPorCategoriaETipo(null, null)).thenReturn(List.of(
                    total(Categoria.SALARIO, TipoLancamento.ENTRADA, "0.10"),
                    total(Categoria.VENDAS, TipoLancamento.ENTRADA, "0.20")));

            ResumoResponse resumo = servico.resumo(null, null);

            assertThat(resumo.totalEntradas()).isEqualTo(new BigDecimal("0.30"));
            assertThat(resumo.totalSaidas()).isEqualTo(new BigDecimal("0.00"));
            assertThat(resumo.saldo()).isEqualTo(new BigDecimal("0.30"));
        }

        @Test
        @DisplayName("RN-06: categorias em ordem alfabética, cada uma com entradas e saídas")
        void deveOrdenarCategoriasAlfabeticamente() {
            when(repositorio.totaisPorCategoriaETipo(null, null)).thenReturn(List.of(
                    total(Categoria.SALARIO, TipoLancamento.ENTRADA, "3500.00"),
                    total(Categoria.MORADIA, TipoLancamento.SAIDA, "1200.50"),
                    total(Categoria.ALIMENTACAO, TipoLancamento.SAIDA, "300.00"),
                    total(Categoria.ALIMENTACAO, TipoLancamento.ENTRADA, "50.00")));

            ResumoResponse resumo = servico.resumo(null, null);

            assertThat(resumo.porCategoria()).containsExactly(
                    new TotalCategoria(Categoria.ALIMENTACAO, new BigDecimal("50.00"), new BigDecimal("300.00")),
                    new TotalCategoria(Categoria.MORADIA, new BigDecimal("0.00"), new BigDecimal("1200.50")),
                    new TotalCategoria(Categoria.SALARIO, new BigDecimal("3500.00"), new BigDecimal("0.00")));
            assertThat(resumo.saldo()).isEqualTo(new BigDecimal("2049.50"));
        }

        @Test
        @DisplayName("RN-06: sem lançamentos, totais zerados e lista de categorias vazia")
        void deveDevolverResumoZerado_quandoNaoHaLancamentos() {
            when(repositorio.totaisPorCategoriaETipo(null, null)).thenReturn(List.of());

            ResumoResponse resumo = servico.resumo(null, null);

            assertThat(resumo).isEqualTo(new ResumoResponse(new BigDecimal("0.00"), new BigDecimal("0.00"),
                    new BigDecimal("0.00"), List.of()));
        }

        @Test
        @DisplayName("RF-06: saldo do período pode ser negativo (RN-04 vale para o saldo total, não para o período)")
        void devePermitirSaldoNegativo_noResumoDoPeriodo() {
            when(repositorio.totaisPorCategoriaETipo(HOJE, HOJE)).thenReturn(List.of(
                    total(Categoria.MORADIA, TipoLancamento.SAIDA, "80.00")));

            ResumoResponse resumo = servico.resumo(HOJE, HOJE);

            assertThat(resumo.saldo()).isEqualTo(new BigDecimal("-80.00"));
        }

        @Test
        @DisplayName("RF-06: período invertido é recusado sem consultar o banco")
        void deveRecusarResumo_quandoPeriodoInvertido() {
            assertThatThrownBy(() -> servico.resumo(HOJE, HOJE.minusDays(1)))
                    .isInstanceOf(RequisicaoInvalidaException.class);

            verifyNoInteractions(repositorio);
        }
    }
}
