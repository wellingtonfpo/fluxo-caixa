package br.edu.ads.fluxocaixa.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.Lancamento;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;
import br.edu.ads.fluxocaixa.dto.LancamentoRequest;
import br.edu.ads.fluxocaixa.dto.FiltroLancamentos;
import br.edu.ads.fluxocaixa.dto.ErroResponse.ErroCampo;
import br.edu.ads.fluxocaixa.exception.DadosInvalidosException;
import br.edu.ads.fluxocaixa.exception.LancamentoFechadoException;
import br.edu.ads.fluxocaixa.exception.LancamentoNaoEncontradoException;
import br.edu.ads.fluxocaixa.exception.SaldoInsuficienteException;
import br.edu.ads.fluxocaixa.exception.RequisicaoInvalidaException;
import br.edu.ads.fluxocaixa.repository.LancamentoRepository;
import br.edu.ads.fluxocaixa.support.LancamentoFixtures;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.STRICT_STUBS)
class LancamentoServiceTest {

    @Mock
    private LancamentoRepository repository;

    @Captor
    private ArgumentCaptor<Lancamento> captor;

    private LancamentoService service;

    @BeforeEach
    void configurarServicoComRelogioFixo() {
        // Em Sao Paulo ainda e 08/12, embora em UTC ja seja 09/12.
        Clock clock = Clock.fixed(Instant.parse("2026-12-09T02:30:00Z"),
                ZoneId.of("America/Sao_Paulo"));
        service = new LancamentoService(repository, clock);
    }

    private void configurarSomas(String entradas, String saidas) {
        when(repository.somarPorTipo(TipoLancamento.ENTRADA)).thenReturn(new BigDecimal(entradas));
        when(repository.somarPorTipo(TipoLancamento.SAIDA)).thenReturn(new BigDecimal(saidas));
    }

    private void verificarErroDeData(DadosInvalidosException erro, String mensagemEsperada) {
        assertThat(erro.getMessage()).isEqualTo("Dados inválidos.");
        assertThat(erro.getErros()).extracting(ErroCampo::campo, ErroCampo::mensagem)
                .containsExactly(tuple("data", mensagemEsperada));
    }

    private Lancamento configurarExistente(TipoLancamento tipo, String valor, LocalDate data)
            throws ReflectiveOperationException {
        var existente = LancamentoFixtures.lancamentoExistente(tipo, valor, data);
        when(repository.findById(7L)).thenReturn(Optional.of(existente));
        return existente;
    }

    private void verificarSomenteBuscaSemSaldo() {
        verify(repository).findById(7L);
        verify(repository, never()).somarPorTipo(any(TipoLancamento.class));
        verifyNoMoreInteractions(repository);
    }

    private void verificarBuscaESomas() {
        verify(repository).findById(7L);
        verify(repository).somarPorTipo(TipoLancamento.ENTRADA);
        verify(repository).somarPorTipo(TipoLancamento.SAIDA);
    }

    private void verificarAtualizacaoPersistida(Lancamento existente, Lancamento resultado,
            TipoLancamento tipo, String valor) {
        verify(repository, times(1)).save(captor.capture());
        assertThat(captor.getValue()).isSameAs(existente);
        assertThat(resultado).isSameAs(existente);
        assertThat(existente.getTipo()).isEqualTo(tipo);
        assertThat(existente.getValor()).isEqualByComparingTo(valor);
        assertThat(existente.getValor().scale()).isEqualTo(2);
        verificarBuscaESomas();
        verifyNoMoreInteractions(repository);
    }

    @Nested
    @DisplayName("Listagem de lancamentos")
    class Listagem {

        @Captor
        private ArgumentCaptor<Pageable> pageableCaptor;

        @Captor
        private ArgumentCaptor<Specification<Lancamento>> specificationCaptor;

        private Page<Lancamento> configurarPagina() {
            var pagina = new PageImpl<>(List.of(LancamentoFixtures.lancamento(TipoLancamento.ENTRADA)));
            when(repository.findAll(org.mockito.ArgumentMatchers.<Specification<Lancamento>>any(),
                    any(Pageable.class))).thenReturn(pagina);
            return pagina;
        }

        private Pageable verificarConsultaSemEscrita() {
            verify(repository).findAll(specificationCaptor.capture(), pageableCaptor.capture());
            assertThat(specificationCaptor.getValue()).isNotNull();
            verify(repository, never()).save(any(Lancamento.class));
            verify(repository, never()).delete(any(Lancamento.class));
            verifyNoMoreInteractions(repository);
            return pageableCaptor.getValue();
        }

        @Test
        @DisplayName("L01 | RF-02 | RN-07: usa paginacao e ordenacao padrao")
        void deveUsarPaginacaoEOrdenacaoPadrao() {
            // Arrange
            var pagina = configurarPagina();

            // Act
            var resultado = service.listar(FiltroLancamentos.vazio(), null, null);

            // Assert
            assertThat(resultado).isSameAs(pagina);
            var pageable = verificarConsultaSemEscrita();
            assertThat(pageable.getPageNumber()).isZero();
            assertThat(pageable.getPageSize()).isEqualTo(10);
            assertThat(pageable.getSort().toList())
                    .containsExactly(Sort.Order.desc("data"), Sort.Order.desc("id"));
        }

        @ParameterizedTest(name = "pagina={0}, tamanho={1}, tamanho esperado={2}")
        @CsvSource({"0, 1, 1", "1, 50, 50", "2, , 10"})
        @DisplayName("L02 | RF-02 | RN-07: encaminha limites validos de paginacao")
        void deveEncaminharPaginacaoValida(int numero, Integer tamanho, int tamanhoEsperado) {
            // Arrange
            var pagina = configurarPagina();

            // Act
            var resultado = service.listar(FiltroLancamentos.vazio(), numero, tamanho);

            // Assert
            assertThat(resultado).isSameAs(pagina);
            var pageable = verificarConsultaSemEscrita();
            assertThat(pageable.getPageNumber()).isEqualTo(numero);
            assertThat(pageable.getPageSize()).isEqualTo(tamanhoEsperado);
        }

        @ParameterizedTest(name = "pagina={0}, tamanho={1}")
        @CsvSource({"-1, 10", "0, 0", "0, 51"})
        @DisplayName("L03 | RF-02 | RN-07: recusa paginacao invalida sem consultar")
        void deveRecusarPaginacaoInvalida(int numero, int tamanho) {
            // Arrange
            var filtro = FiltroLancamentos.vazio();

            // Act / Assert
            assertThatThrownBy(() -> service.listar(filtro, numero, tamanho))
                    .isInstanceOf(RequisicaoInvalidaException.class);
            verifyNoInteractions(repository);
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({
                "sem datas, , , ,",
                "somente inicio, 2026-12-01, , ,",
                "somente fim, , 2026-12-08, ,",
                "datas iguais, 2026-12-08, 2026-12-08, ,",
                "intervalo crescente, 2026-12-01, 2026-12-08, ,",
                "filtros combinados, 2026-12-01, 2026-12-08, SAIDA, MORADIA"
        })
        @DisplayName("L04 | RF-02: aceita periodos validos e filtros opcionais")
        void deveAceitarPeriodosValidosEFiltrosOpcionais(String cenario, LocalDate inicio,
                LocalDate fim, TipoLancamento tipo, Categoria categoria) {
            // Arrange
            var filtro = new FiltroLancamentos(tipo, categoria, inicio, fim);
            var pagina = configurarPagina();

            // Act
            var resultado = service.listar(filtro, 0, 10);

            // Assert
            assertThat(resultado).isSameAs(pagina);
            // A Specification e encaminhada; seus predicados no banco pertencem a T2.
            verificarConsultaSemEscrita();
        }

        @Test
        @DisplayName("L05 | RF-02: recusa periodo invertido sem consultar")
        void deveRecusarPeriodoInvertidoNaListagem() {
            // Arrange
            var filtro = new FiltroLancamentos(null, null,
                    LocalDate.of(2026, 12, 8), LocalDate.of(2026, 12, 1));

            // Act / Assert
            assertThatThrownBy(() -> service.listar(filtro, 0, 10))
                    .isInstanceOf(RequisicaoInvalidaException.class);
            verifyNoInteractions(repository);
        }
    }

    @Nested
    @DisplayName("Edicao de lancamentos")
    class Edicao {

        @Test
        @DisplayName("U01 | RF-04 | RN-01/RN-02: atualiza campos e preserva identidade e criacao")
        void deveAtualizarCamposNormalizadosPreservandoIdentidadeECriacao() throws ReflectiveOperationException {
            // Arrange
            var existente = configurarExistente(TipoLancamento.ENTRADA, "100.00", LocalDate.of(2026, 12, 8));
            var request = new LancamentoRequest("  Conta de luz  ", new BigDecimal("20.5"),
                    TipoLancamento.SAIDA, Categoria.MORADIA, LocalDate.of(2026, 12, 7));
            var retorno = LancamentoFixtures.lancamentoComId(7L);
            configurarSomas("200.00", "0.00");
            when(repository.save(any(Lancamento.class))).thenReturn(retorno);

            // Act
            var resultado = service.atualizar(7L, request);

            // Assert
            verify(repository, times(1)).save(captor.capture());
            var salvo = captor.getValue();
            assertThat(salvo).isSameAs(existente);
            assertThat(salvo.getDescricao()).isEqualTo("Conta de luz");
            assertThat(salvo.getValor()).isEqualByComparingTo("20.50");
            assertThat(salvo.getValor().scale()).isEqualTo(2);
            assertThat(salvo.getTipo()).isEqualTo(TipoLancamento.SAIDA);
            assertThat(salvo.getCategoria()).isEqualTo(Categoria.MORADIA);
            assertThat(salvo.getData()).isEqualTo(LocalDate.of(2026, 12, 7));
            assertThat(salvo.getId()).isEqualTo(7L);
            assertThat(salvo.getCriadoEm()).isEqualTo(Instant.parse("2026-11-01T12:00:00Z"));
            assertThat(resultado).isSameAs(retorno).isNotSameAs(salvo);
            verificarBuscaESomas();
            verifyNoMoreInteractions(repository);
        }

        @Test
        @DisplayName("U02 | RF-04 | RN-03/RN-04/RN-05: inexistencia precede demais regras")
        void deveRecusarIdInexistenteAntesDeValidarEdicao() {
            // Arrange
            when(repository.findById(7L)).thenReturn(Optional.empty());
            // Uma saida de 100.01 seria inviavel em um saldo de 100.00; nao consultar somas.
            var request = LancamentoFixtures.requestSaida("100.01", LocalDate.of(2026, 12, 9));

            // Act / Assert
            assertThatThrownBy(() -> service.atualizar(7L, request))
                    .isInstanceOf(LancamentoNaoEncontradoException.class);
            verify(repository, never()).save(any(Lancamento.class));
            verificarSomenteBuscaSemSaldo();
        }

        @ParameterizedTest(name = "{0} dias: data original={1}, permitida={2}")
        @CsvSource({"30, 2026-11-08, true", "31, 2026-11-07, false"})
        @DisplayName("U03 | RF-04 | RN-05: respeita limite inclusivo de 30 dias")
        void deveValidarJanelaDeEdicao(int dias, LocalDate dataOriginal, boolean permitida)
                throws ReflectiveOperationException {
            // Arrange
            var existente = configurarExistente(TipoLancamento.ENTRADA, "100.00", dataOriginal);
            var request = LancamentoFixtures.requestEntrada("100.00", LocalDate.of(2026, 12, 8));
            if (permitida) {
                configurarSomas("100.00", "0.00");
                when(repository.save(any(Lancamento.class))).thenAnswer(i -> i.getArgument(0));

                // Act
                var resultado = service.atualizar(7L, request);

                // Assert
                verificarAtualizacaoPersistida(existente, resultado, TipoLancamento.ENTRADA, "100.00");
                assertThat(existente.getData()).isEqualTo(LocalDate.of(2026, 12, 8));
            } else {
                // Act / Assert
                assertThatThrownBy(() -> service.atualizar(7L, request))
                        .isInstanceOf(LancamentoFechadoException.class);
                verify(repository, never()).save(any(Lancamento.class));
                verificarSomenteBuscaSemSaldo();
            }
        }

        @ParameterizedTest(name = "{0}: nova data={1}, permitida={2}")
        @CsvSource({"hoje, 2026-12-08, true,", "ontem, 2026-12-07, true,",
                "amanha, 2026-12-09, false, não pode ser futura",
                "antes do minimo, 1999-12-31, false, não pode ser anterior a 2000-01-01",
                "minimo permitido, 2000-01-01, true,"})
        @DisplayName("U04 | RF-04 | RN-03/RN-05: nova data independe da janela original")
        void deveValidarNovaDataDeLancamentoAberto(String cenario, LocalDate novaData, boolean permitida,
                String mensagemEsperada)
                throws ReflectiveOperationException {
            // Arrange
            var existente = configurarExistente(TipoLancamento.ENTRADA, "100.00", LocalDate.of(2026, 12, 8));
            var request = LancamentoFixtures.requestEntrada("100.00", novaData);
            if (permitida) {
                configurarSomas("100.00", "0.00");
                when(repository.save(any(Lancamento.class))).thenAnswer(i -> i.getArgument(0));

                // Act
                var resultado = service.atualizar(7L, request);

                // Assert
                verificarAtualizacaoPersistida(existente, resultado, TipoLancamento.ENTRADA, "100.00");
                assertThat(existente.getData()).isEqualTo(novaData);
            } else {
                // Act / Assert
                assertThatThrownBy(() -> service.atualizar(7L, request))
                        .isInstanceOfSatisfying(DadosInvalidosException.class,
                                erro -> verificarErroDeData(erro, mensagemEsperada));
                verify(repository, never()).save(any(Lancamento.class));
                verificarSomenteBuscaSemSaldo();
            }
        }

        @Test
        @DisplayName("U05 | RF-04 | RN-03/RN-04/RN-05: fechamento precede data e saldo")
        void deveRecusarEdicaoFechadaAntesDeDataFuturaESaldo() throws ReflectiveOperationException {
            // Arrange
            configurarExistente(TipoLancamento.ENTRADA, "100.00", LocalDate.of(2026, 11, 7));
            // Com entradas de 100.00 e nenhuma saida, a troca por saida seria inviavel.
            var request = LancamentoFixtures.requestSaida("100.01", LocalDate.of(2026, 12, 9));

            // Act / Assert
            assertThatThrownBy(() -> service.atualizar(7L, request)).isInstanceOf(LancamentoFechadoException.class);
            verify(repository, never()).save(any(Lancamento.class));
            verificarSomenteBuscaSemSaldo();
        }

        @Test
        @DisplayName("U06 | RF-04 | RN-04: permite reduzir entrada ate saldo zero")
        void devePermitirReducaoDeEntradaAteSaldoZero() throws ReflectiveOperationException {
            // Arrange
            var existente = configurarExistente(TipoLancamento.ENTRADA, "100.00", LocalDate.of(2026, 12, 8));
            var request = LancamentoFixtures.requestEntrada("60.00", LocalDate.of(2026, 12, 8));
            configurarSomas("100.00", "60.00");
            when(repository.save(any(Lancamento.class))).thenAnswer(i -> i.getArgument(0));

            // Act
            var resultado = service.atualizar(7L, request);

            // Assert
            verificarAtualizacaoPersistida(existente, resultado, TipoLancamento.ENTRADA, "60.00");
        }

        @Test
        @DisplayName("U07 | RF-04 | RN-04: recusa reducao de entrada com saldo negativo")
        void deveRecusarReducaoDeEntradaComSaldoNegativo() throws ReflectiveOperationException {
            // Arrange
            configurarExistente(TipoLancamento.ENTRADA, "100.00", LocalDate.of(2026, 12, 8));
            var request = LancamentoFixtures.requestEntrada("59.99", LocalDate.of(2026, 12, 8));
            configurarSomas("100.00", "60.00");

            // Act / Assert
            assertThatThrownBy(() -> service.atualizar(7L, request)).isInstanceOf(SaldoInsuficienteException.class);
            // A entidade pode ter sido alterada em memoria; rollback pertence aos testes T4.
            verify(repository, never()).save(any(Lancamento.class));
            verificarBuscaESomas();
            verifyNoMoreInteractions(repository);
        }

        @Test
        @DisplayName("U08 | RF-04 | RN-04: permite trocar entrada por saida no limite zero")
        void devePermitirTrocaDeEntradaPorSaidaComSaldoZero() throws ReflectiveOperationException {
            // Arrange
            var existente = configurarExistente(TipoLancamento.ENTRADA, "100.00", LocalDate.of(2026, 12, 8));
            var request = LancamentoFixtures.requestSaida("100.00", LocalDate.of(2026, 12, 8));
            configurarSomas("200.00", "0.00");
            when(repository.save(any(Lancamento.class))).thenAnswer(i -> i.getArgument(0));

            // Act
            var resultado = service.atualizar(7L, request);

            // Assert
            verificarAtualizacaoPersistida(existente, resultado, TipoLancamento.SAIDA, "100.00");
        }

        @Test
        @DisplayName("U09 | RF-04 | RN-04: recusa troca de entrada por saida com saldo negativo")
        void deveRecusarTrocaDeEntradaPorSaidaComSaldoNegativo() throws ReflectiveOperationException {
            // Arrange
            configurarExistente(TipoLancamento.ENTRADA, "100.00", LocalDate.of(2026, 12, 8));
            var request = LancamentoFixtures.requestSaida("100.01", LocalDate.of(2026, 12, 8));
            configurarSomas("200.00", "0.00");

            // Act / Assert
            assertThatThrownBy(() -> service.atualizar(7L, request)).isInstanceOf(SaldoInsuficienteException.class);
            verify(repository, never()).save(any(Lancamento.class));
            verificarBuscaESomas();
            verifyNoMoreInteractions(repository);
        }

        @Test
        @DisplayName("U10 | RF-04 | RN-04: permite trocar saida por entrada")
        void devePermitirTrocaDeSaidaPorEntrada() throws ReflectiveOperationException {
            // Arrange
            var existente = configurarExistente(TipoLancamento.SAIDA, "40.00", LocalDate.of(2026, 12, 8));
            var request = new LancamentoRequest("Venda recebida", new BigDecimal("10.00"),
                    TipoLancamento.ENTRADA, Categoria.VENDAS, LocalDate.of(2026, 12, 7));
            configurarSomas("100.00", "40.00");
            when(repository.save(any(Lancamento.class))).thenAnswer(i -> i.getArgument(0));

            // Act
            var resultado = service.atualizar(7L, request);

            // Assert
            verificarAtualizacaoPersistida(existente, resultado, TipoLancamento.ENTRADA, "10.00");
            assertThat(existente.getDescricao()).isEqualTo("Venda recebida");
            assertThat(existente.getCategoria()).isEqualTo(Categoria.VENDAS);
            assertThat(existente.getData()).isEqualTo(LocalDate.of(2026, 12, 7));
            assertThat(existente.getId()).isEqualTo(7L);
            assertThat(existente.getCriadoEm()).isEqualTo(Instant.parse("2026-11-01T12:00:00Z"));
        }
    }

    @Nested
    @DisplayName("Exclusao de lancamentos")
    class Exclusao {

        private void verificarExclusao(Lancamento existente) {
            verify(repository, times(1)).delete(captor.capture());
            assertThat(captor.getValue()).isSameAs(existente);
            verify(repository, never()).save(any(Lancamento.class));
            verificarBuscaESomas();
            verifyNoMoreInteractions(repository);
        }

        @Test
        @DisplayName("D01 | RF-05: recusa identificador inexistente antes de consultar saldo")
        void deveRecusarExclusaoDeIdInexistente() {
            // Arrange
            when(repository.findById(7L)).thenReturn(Optional.empty());

            // Act / Assert
            assertThatThrownBy(() -> service.excluir(7L)).isInstanceOf(LancamentoNaoEncontradoException.class);
            verify(repository, never()).delete(any(Lancamento.class));
            verificarSomenteBuscaSemSaldo();
        }

        @ParameterizedTest(name = "{0} dias: data original={1}, permitida={2}")
        @CsvSource({"30, 2026-11-08, true", "31, 2026-11-07, false"})
        @DisplayName("D02 | RF-05 | RN-05: respeita limite inclusivo de 30 dias")
        void deveValidarJanelaDeExclusao(int dias, LocalDate dataOriginal, boolean permitida)
                throws ReflectiveOperationException {
            // Arrange
            var existente = configurarExistente(TipoLancamento.ENTRADA, "100.00", dataOriginal);
            if (permitida) {
                configurarSomas("100.00", "0.00");

                // Act
                service.excluir(7L);

                // Assert
                verificarExclusao(existente);
            } else {
                // Act / Assert
                assertThatThrownBy(() -> service.excluir(7L)).isInstanceOf(LancamentoFechadoException.class);
                verify(repository, never()).delete(any(Lancamento.class));
                verificarSomenteBuscaSemSaldo();
            }
        }

        @Test
        @DisplayName("D03 | RF-05 | RN-04: permite excluir uma saida")
        void deveExcluirExatamenteASaidaEncontrada() throws ReflectiveOperationException {
            // Arrange
            var existente = configurarExistente(TipoLancamento.SAIDA, "40.00", LocalDate.of(2026, 12, 8));
            configurarSomas("100.00", "40.00");

            // Act
            service.excluir(7L);

            // Assert
            verificarExclusao(existente);
        }

        @Test
        @DisplayName("D04 | RF-05 | RN-04: permite excluir entrada deixando saldo zero")
        void deveExcluirEntradaQuandoSaldoResultanteForZero() throws ReflectiveOperationException {
            // Arrange
            var existente = configurarExistente(TipoLancamento.ENTRADA, "100.00", LocalDate.of(2026, 12, 8));
            configurarSomas("100.00", "0.00");

            // Act
            service.excluir(7L);

            // Assert
            verificarExclusao(existente);
        }

        @Test
        @DisplayName("D05 | RF-05 | RN-04: recusa excluir entrada que sustenta saidas")
        void deveRecusarExclusaoDeEntradaQueSustentaSaidas() throws ReflectiveOperationException {
            // Arrange
            configurarExistente(TipoLancamento.ENTRADA, "100.00", LocalDate.of(2026, 12, 8));
            configurarSomas("100.00", "0.01");

            // Act / Assert
            assertThatThrownBy(() -> service.excluir(7L)).isInstanceOf(SaldoInsuficienteException.class);
            verify(repository, never()).delete(any(Lancamento.class));
            verificarBuscaESomas();
            verifyNoMoreInteractions(repository);
        }

        @Test
        @DisplayName("D06 | RF-05 | RN-04/RN-05: fechamento precede saldo na exclusao")
        void deveRecusarExclusaoFechadaAntesDeConsultarSaldo() throws ReflectiveOperationException {
            // Arrange
            configurarExistente(TipoLancamento.ENTRADA, "100.00", LocalDate.of(2026, 11, 7));
            // Com entradas de 100.00 e saidas de 0.01, excluir seria inviavel.
            // Nao configurar somas: a janela deve impedir qualquer consulta financeira.

            // Act / Assert
            assertThatThrownBy(() -> service.excluir(7L)).isInstanceOf(LancamentoFechadoException.class);
            verify(repository, never()).delete(any(Lancamento.class));
            verificarSomenteBuscaSemSaldo();
        }
    }

    @Nested
    @DisplayName("Criacao de lancamentos")
    class Criacao {

        @Test
        @DisplayName("C01 | RF-01 | RN-01/RN-02: persiste entrada normalizada e propaga retorno")
        void devePersistirEntradaNormalizadaEPropagarRetornoDoRepositorio() throws ReflectiveOperationException {
            // Arrange
            var request = new LancamentoRequest("  Salario mensal  ", new BigDecimal("10.2"),
                    TipoLancamento.ENTRADA, Categoria.SALARIO, LocalDate.of(2026, 12, 8));
            var retornoRepositorio = LancamentoFixtures.lancamentoComId(7L);
            configurarSomas("0.00", "0.00");
            when(repository.save(any(Lancamento.class))).thenReturn(retornoRepositorio);

            // Act
            var resultado = service.criar(request);

            // Assert
            verify(repository, times(1)).save(captor.capture());
            var salvo = captor.getValue();
            assertThat(salvo.getDescricao()).isEqualTo("Salario mensal");
            assertThat(salvo.getValor()).isEqualByComparingTo("10.20");
            assertThat(salvo.getValor().scale()).isEqualTo(2);
            assertThat(salvo.getTipo()).isEqualTo(TipoLancamento.ENTRADA);
            assertThat(salvo.getCategoria()).isEqualTo(Categoria.SALARIO);
            assertThat(salvo.getData()).isEqualTo(LocalDate.of(2026, 12, 8));
            assertThat(salvo.getCriadoEm()).isEqualTo(Instant.parse("2026-12-09T02:30:00Z"));
            assertThat(resultado).isSameAs(retornoRepositorio).isNotSameAs(salvo);
        }

        @ParameterizedTest(name = "{0}: data={1}, permitida={2}")
        @CsvSource({
                "hoje, 2026-12-08, true,",
                "ontem, 2026-12-07, true,",
                "amanha, 2026-12-09, false, não pode ser futura",
                "antes do minimo, 1999-12-31, false, não pode ser anterior a 2000-01-01",
                "minimo permitido, 2000-01-01, true,"
        })
        @DisplayName("C02 | RF-01 | RN-03 e modelo: respeita limites de data em Sao Paulo")
        void deveValidarLimitesDaDataNoFusoDeSaoPaulo(String cenario, LocalDate data, boolean permitida,
                String mensagemEsperada) {
            // Arrange
            var base = LancamentoFixtures.requestValido();
            var request = new LancamentoRequest(base.descricao(), base.valor(), base.tipo(), base.categoria(), data);
            if (permitida) {
                configurarSomas("0.00", "0.00");
                when(repository.save(any(Lancamento.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

                // Act
                var resultado = service.criar(request);

                // Assert
                verify(repository, times(1)).save(captor.capture());
                assertThat(captor.getValue().getData()).isEqualTo(data);
                assertThat(resultado).isSameAs(captor.getValue());
            } else {
                // Act / Assert
                assertThatThrownBy(() -> service.criar(request))
                        .isInstanceOfSatisfying(DadosInvalidosException.class,
                                erro -> verificarErroDeData(erro, mensagemEsperada));
                verify(repository, never()).save(any(Lancamento.class));
                verifyNoInteractions(repository);
            }
        }

        @Test
        @DisplayName("C03 | RF-01 | RN-04: permite saida que deixa saldo exatamente zero")
        void devePermitirSaidaQueDeixaSaldoExatamenteZero() {
            // Arrange
            var request = LancamentoFixtures.requestSaida("100.00", LocalDate.of(2026, 12, 8));
            configurarSomas("100.00", "0.00");
            when(repository.save(any(Lancamento.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

            // Act
            var resultado = service.criar(request);

            // Assert
            verify(repository, times(1)).save(captor.capture());
            var salvo = captor.getValue();
            assertThat(salvo.getDescricao()).isEqualTo("Conta de luz");
            assertThat(salvo.getValor()).isEqualByComparingTo("100.00");
            assertThat(salvo.getValor().scale()).isEqualTo(2);
            assertThat(salvo.getTipo()).isEqualTo(TipoLancamento.SAIDA);
            assertThat(salvo.getCategoria()).isEqualTo(Categoria.MORADIA);
            assertThat(salvo.getData()).isEqualTo(LocalDate.of(2026, 12, 8));
            assertThat(salvo.getCriadoEm()).isEqualTo(Instant.parse("2026-12-09T02:30:00Z"));
            assertThat(resultado).isSameAs(salvo);
            verify(repository).somarPorTipo(TipoLancamento.ENTRADA);
            verify(repository).somarPorTipo(TipoLancamento.SAIDA);
            verifyNoMoreInteractions(repository);
        }

        @Test
        @DisplayName("C04 | RF-01 | RN-04: recusa saldo negativo em um centavo")
        void deveRecusarSaidaQueDeixaSaldoNegativoEmUmCentavo() {
            // Arrange
            var request = LancamentoFixtures.requestSaida("100.01", LocalDate.of(2026, 12, 8));
            configurarSomas("100.00", "0.00");

            // Act / Assert
            assertThatThrownBy(() -> service.criar(request)).isInstanceOf(SaldoInsuficienteException.class);
            verify(repository, never()).save(any(Lancamento.class));
            verify(repository).somarPorTipo(TipoLancamento.ENTRADA);
            verify(repository).somarPorTipo(TipoLancamento.SAIDA);
            verifyNoMoreInteractions(repository);
        }

        @Test
        @DisplayName("C05 | RF-01 | RN-03/RN-04: valida data antes de consultar saldo")
        void deveRecusarDataFuturaAntesDeConsultarSaldoOuPersistir() {
            // Arrange
            // Saida de 100.01 excederia saldo de 100.00, mas nenhuma soma deve ser consultada.
            var request = LancamentoFixtures.requestSaida("100.01", LocalDate.of(2026, 12, 9));

            // Act / Assert
            assertThatThrownBy(() -> service.criar(request))
                    .isInstanceOfSatisfying(DadosInvalidosException.class,
                            erro -> verificarErroDeData(erro, "não pode ser futura"));
            verify(repository, never()).somarPorTipo(any(TipoLancamento.class));
            verify(repository, never()).save(any(Lancamento.class));
            verifyNoInteractions(repository);
        }
    }

    @Nested
    @DisplayName("Consulta por identificador")
    class Consulta {

        @Test
        @DisplayName("B01 | RF-03: retorna lancamento existente sem escrever")
        void deveRetornarLancamentoExistenteSemOperacoesDeEscrita() throws ReflectiveOperationException {
            // Arrange
            var existente = LancamentoFixtures.lancamentoComId(7L);
            when(repository.findById(7L)).thenReturn(Optional.of(existente));

            // Act
            var resultado = service.buscar(7L);

            // Assert
            assertThat(resultado).isSameAs(existente);
            verify(repository).findById(7L);
            verifyNoMoreInteractions(repository);
        }

        @Test
        @DisplayName("B02 | RF-03: recusa identificador inexistente sem escrever")
        void deveRecusarLancamentoInexistenteSemOperacoesDeEscrita() {
            // Arrange
            when(repository.findById(99L)).thenReturn(Optional.empty());

            // Act / Assert
            assertThatThrownBy(() -> service.buscar(99L)).isInstanceOf(LancamentoNaoEncontradoException.class);
            verify(repository).findById(99L);
            verifyNoMoreInteractions(repository);
        }
    }
}
