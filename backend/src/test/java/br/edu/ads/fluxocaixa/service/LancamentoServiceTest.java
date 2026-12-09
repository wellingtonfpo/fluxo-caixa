package br.edu.ads.fluxocaixa.service;

import static br.edu.ads.fluxocaixa.support.LancamentoTestData.CLOCK_FIXO;
import static br.edu.ads.fluxocaixa.support.LancamentoTestData.HOJE;
import static br.edu.ads.fluxocaixa.support.LancamentoTestData.INSTANTE_FIXO;
import static br.edu.ads.fluxocaixa.support.LancamentoTestData.umaEntrada;
import static br.edu.ads.fluxocaixa.support.LancamentoTestData.umaEntradaRequest;
import static br.edu.ads.fluxocaixa.support.LancamentoTestData.umaSaida;
import static br.edu.ads.fluxocaixa.support.LancamentoTestData.umaSaidaRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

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
import br.edu.ads.fluxocaixa.repository.LancamentoRepository;
import br.edu.ads.fluxocaixa.repository.TotalPorCategoriaETipo;

@ExtendWith(MockitoExtension.class)
class LancamentoServiceTest {

    @Mock
    private LancamentoRepository repository;

    private LancamentoService service;

    @BeforeEach
    void configurar() {
        service = new LancamentoService(repository, CLOCK_FIXO);
    }

    private void stubSaldo(String entradas, String saidas) {
        when(repository.somarPorTipo(TipoLancamento.ENTRADA)).thenReturn(new BigDecimal(entradas));
        when(repository.somarPorTipo(TipoLancamento.SAIDA)).thenReturn(new BigDecimal(saidas));
    }

    // ------------------------------------------------------------------ criação (RF-01)

    @Test
    @DisplayName("RF-01 / RN-01 / RN-02: deve criar entrada com descrição aparada, escala 2 e criadoEm do Clock")
    void deveCriarEntradaComValorNormalizadoEInstanteDoClock_quandoDadosValidos() {
        // Arrange
        LancamentoRequest request = umaEntradaRequest()
                .comDescricao("  Bônus anual  ")
                .comValor("10")
                .build();
        stubSaldo("0.00", "0.00");
        when(repository.save(any(Lancamento.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        Lancamento salvo = service.criar(request);

        // Assert
        ArgumentCaptor<Lancamento> captor = ArgumentCaptor.forClass(Lancamento.class);
        verify(repository).save(captor.capture());
        Lancamento persistido = captor.getValue();

        assertThat(salvo).isSameAs(persistido);
        assertThat(persistido.getDescricao()).isEqualTo("Bônus anual");
        assertThat(persistido.getValor()).isEqualTo(new BigDecimal("10.00"));
        assertThat(persistido.getValor().scale()).isEqualTo(2);
        assertThat(persistido.getTipo()).isEqualTo(TipoLancamento.ENTRADA);
        assertThat(persistido.getCategoria()).isEqualTo(Categoria.SALARIO);
        assertThat(persistido.getData()).isEqualTo(HOJE);
        assertThat(persistido.getCriadoEm()).isEqualTo(INSTANTE_FIXO);
    }

    @ParameterizedTest
    @MethodSource("datasValidas")
    @DisplayName("RN-03: deve aceitar datas de hoje, ontem e 2000-01-01 ao criar lançamento")
    void deveAceitarDatasValidasAoCriar(LocalDate dataValida) {
        // Arrange
        LancamentoRequest request = umaEntradaRequest().comData(dataValida).build();
        stubSaldo("0.00", "0.00");
        when(repository.save(any(Lancamento.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        Lancamento resultado = service.criar(request);

        // Assert
        assertThat(resultado.getData()).isEqualTo(dataValida);
        verify(repository).save(any(Lancamento.class));
    }

    static Stream<LocalDate> datasValidas() {
        return Stream.of(
                HOJE,
                HOJE.minusDays(1),
                LocalDate.of(2000, 1, 1));
    }

    @ParameterizedTest
    @MethodSource("datasInvalidas")
    @DisplayName("RN-03: deve recusar data futura ou anterior a 2000-01-01 sem salvar")
    void deveRecusarDatasInvalidasAoCriar(LocalDate dataInvalida, String mensagemEsperada) {
        // Arrange
        LancamentoRequest request = umaEntradaRequest().comData(dataInvalida).build();

        // Act & Assert
        assertThatThrownBy(() -> service.criar(request))
                .isInstanceOf(DadosInvalidosException.class)
                .satisfies(ex -> {
                    var erro = (DadosInvalidosException) ex;
                    assertThat(erro.getErros()).hasSize(1);
                    assertThat(erro.getErros().getFirst().campo()).isEqualTo("data");
                    assertThat(erro.getErros().getFirst().mensagem()).isEqualTo(mensagemEsperada);
                });

        verify(repository, never()).save(any());
    }

    static Stream<Arguments> datasInvalidas() {
        return Stream.of(
                Arguments.of(HOJE.plusDays(1), "não pode ser futura"),
                Arguments.of(LocalDate.of(1999, 12, 31), "não pode ser anterior a 2000-01-01"));
    }

    @Test
    @DisplayName("RN-04: deve permitir saída quando o saldo resultante for exatamente zero")
    void devePermitirSaida_quandoSaldoResultanteForExatamenteZero() {
        // Arrange
        LancamentoRequest saida = umaSaidaRequest().comValor("100.00").build();
        stubSaldo("100.00", "0.00");
        when(repository.save(any(Lancamento.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        Lancamento salvo = service.criar(saida);

        // Assert
        assertThat(salvo.getValor()).isEqualByComparingTo("100.00");
        verify(repository).save(any(Lancamento.class));
    }

    @Test
    @DisplayName("RN-04: deve recusar saída quando o saldo resultante ficar negativo em um centavo")
    void deveRecusarSaida_quandoSaldoResultanteForNegativoEmUmCentavo() {
        // Arrange
        LancamentoRequest saida = umaSaidaRequest().comValor("100.01").build();
        stubSaldo("100.00", "0.00");

        // Act & Assert
        assertThatThrownBy(() -> service.criar(saida))
                .isInstanceOf(SaldoInsuficienteException.class);

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("RF-01 / RN-03 / RN-04: na criação, validação de data deve preceder verificação de saldo")
    void devePriorizarValidacaoDeDataSobreSaldo_quandoCriarComDataFuturaESaldoNegativo() {
        // Arrange
        LancamentoRequest saidaFuturaSemSaldo = umaSaidaRequest()
                .comData(HOJE.plusDays(1))
                .comValor("500.00")
                .build();

        // Act & Assert
        assertThatThrownBy(() -> service.criar(saidaFuturaSemSaldo))
                .isInstanceOf(DadosInvalidosException.class);

        verify(repository, never()).somarPorTipo(any());
        verify(repository, never()).save(any());
    }

    // ------------------------------------------------------------------ consulta (RF-03)

    @Test
    @DisplayName("RF-03: deve retornar o lançamento quando o id existir")
    void deveRetornarLancamento_quandoIdExistir() {
        // Arrange
        Lancamento esperado = umaEntrada().build();
        when(repository.findById(7L)).thenReturn(Optional.of(esperado));

        // Act
        Lancamento encontrado = service.buscar(7L);

        // Assert
        assertThat(encontrado).isSameAs(esperado);
    }

    @Test
    @DisplayName("RF-03: deve lançar LancamentoNaoEncontradoException quando o id não existir")
    void deveLancarExcecaoNaoEncontrado_quandoIdNaoExistir() {
        // Arrange
        when(repository.findById(99L)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> service.buscar(99L))
                .isInstanceOf(LancamentoNaoEncontradoException.class)
                .hasMessageContaining("99");
    }

    // ------------------------------------------------------------------ edição (RF-04)

    @Test
    @DisplayName("RF-04 / RN-05: deve atualizar lançamento com exatamente 30 dias")
    void deveAtualizarLancamento_quandoDataExistenteTiverExatamente30Dias() {
        // Arrange
        LocalDate limite30Dias = HOJE.minusDays(30);
        Lancamento existente = umaEntrada().comData(limite30Dias).comValor("200.00").build();
        LancamentoRequest novosDados = umaEntradaRequest()
                .comDescricao("  Freela atualizado  ")
                .comValor("250.5")
                .comCategoria(Categoria.VENDAS)
                .comData(HOJE)
                .build();

        when(repository.findById(1L)).thenReturn(Optional.of(existente));
        stubSaldo("200.00", "0.00");
        when(repository.save(any(Lancamento.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        Lancamento atualizado = service.atualizar(1L, novosDados);

        // Assert
        ArgumentCaptor<Lancamento> captor = ArgumentCaptor.forClass(Lancamento.class);
        verify(repository).save(captor.capture());
        Lancamento salvo = captor.getValue();

        assertThat(atualizado).isSameAs(salvo);
        assertThat(salvo.getDescricao()).isEqualTo("Freela atualizado");
        assertThat(salvo.getValor()).isEqualTo(new BigDecimal("250.50"));
        assertThat(salvo.getCategoria()).isEqualTo(Categoria.VENDAS);
        assertThat(salvo.getData()).isEqualTo(HOJE);
    }

    @Test
    @DisplayName("RN-05: deve recusar atualização quando lançamento existente tiver 31 dias")
    void deveRecusarAtualizacao_quandoDataExistenteTiver31Dias() {
        // Arrange
        Lancamento fechado = umaEntrada().comData(HOJE.minusDays(31)).build();
        when(repository.findById(1L)).thenReturn(Optional.of(fechado));

        // Act & Assert
        assertThatThrownBy(() -> service.atualizar(1L, umaEntradaRequest().build()))
                .isInstanceOf(LancamentoFechadoException.class);

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("RN-05: deve permitir alterar nova data para mais de 30 dias atrás quando existente ainda estiver aberto")
    void devePermitirAlterarDataParaMaisDe30DiasAtras_quandoLancamentoExistenteAindaEstiverAberto() {
        // Arrange
        Lancamento existente = umaEntrada().comData(HOJE).comValor("100.00").build();
        LocalDate dataAntigaValida = HOJE.minusDays(45);
        LancamentoRequest novosDados = umaEntradaRequest()
                .comValor("100.00")
                .comData(dataAntigaValida)
                .build();

        when(repository.findById(1L)).thenReturn(Optional.of(existente));
        stubSaldo("100.00", "0.00");
        when(repository.save(any(Lancamento.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        Lancamento atualizado = service.atualizar(1L, novosDados);

        // Assert
        assertThat(atualizado.getData()).isEqualTo(dataAntigaValida);
        verify(repository).save(existente);
    }

    @Test
    @DisplayName("RN-04: deve recusar atualização quando trocar entrada por saída deixar o saldo negativo")
    void deveRecusarAtualizacao_quandoTrocarEntradaPorSaidaDeixarSaldoNegativo() {
        // Arrange
        Lancamento existente = umaEntrada().comValor("100.00").build();
        LancamentoRequest trocaParaSaida = umaSaidaRequest().comValor("0.01").build();

        when(repository.findById(1L)).thenReturn(Optional.of(existente));
        stubSaldo("100.00", "0.00");

        // Act & Assert
        assertThatThrownBy(() -> service.atualizar(1L, trocaParaSaida))
                .isInstanceOf(SaldoInsuficienteException.class);

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("RN-04: deve permitir atualização quando reduzir entrada deixar o saldo exatamente zero")
    void devePermitirAtualizacao_quandoReduzirEntradaDeixarSaldoExatamenteZero() {
        // Arrange
        Lancamento existente = umaEntrada().comValor("150.00").build();
        LancamentoRequest entradaReduzida = umaEntradaRequest().comValor("100.00").build();

        when(repository.findById(1L)).thenReturn(Optional.of(existente));
        stubSaldo("150.00", "100.00");
        when(repository.save(any(Lancamento.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        Lancamento salvo = service.atualizar(1L, entradaReduzida);

        // Assert
        assertThat(salvo.getValor()).isEqualByComparingTo("100.00");
        verify(repository).save(existente);
    }

    @Test
    @DisplayName("RN-04: deve permitir atualização quando trocar saída por entrada mesmo com saldo zerado")
    void devePermitirAtualizacao_quandoTrocarSaidaPorEntrada() {
        // Arrange
        Lancamento existente = umaSaida().comValor("50.00").build();
        LancamentoRequest trocaParaEntrada = umaEntradaRequest().comValor("50.00").build();

        when(repository.findById(1L)).thenReturn(Optional.of(existente));
        stubSaldo("50.00", "50.00");
        when(repository.save(any(Lancamento.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        Lancamento salvo = service.atualizar(1L, trocaParaEntrada);

        // Assert
        assertThat(salvo.getTipo()).isEqualTo(TipoLancamento.ENTRADA);
        verify(repository).save(existente);
    }

    @Test
    @DisplayName("RF-04: na edição, existência do id (404) deve preceder todas as demais validações")
    void deveLancarNaoEncontradoAntesDeOutrasRegras_quandoAtualizarIdInexistente() {
        // Arrange
        when(repository.findById(404L)).thenReturn(Optional.empty());
        LancamentoRequest comDataFutura = umaEntradaRequest().comData(HOJE.plusDays(1)).build();

        // Act & Assert
        assertThatThrownBy(() -> service.atualizar(404L, comDataFutura))
                .isInstanceOf(LancamentoNaoEncontradoException.class);

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("RF-04 / RN-05 / RN-03: na edição, janela de edição deve preceder validação de data e saldo")
    void devePriorizarJanelaDeEdicaoSobreDataESaldo_quandoAtualizarLancamentoFechadoComDataFutura() {
        // Arrange
        Lancamento fechado = umaEntrada().comData(HOJE.minusDays(31)).build();
        LancamentoRequest dadosInvalidos = umaSaidaRequest()
                .comData(HOJE.plusDays(2))
                .comValor("9999.00")
                .build();
        when(repository.findById(1L)).thenReturn(Optional.of(fechado));

        // Act & Assert
        assertThatThrownBy(() -> service.atualizar(1L, dadosInvalidos))
                .isInstanceOf(LancamentoFechadoException.class);

        verify(repository, never()).somarPorTipo(any());
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("RF-04 / RN-03 / RN-04: na edição de lançamento aberto, validação de data deve preceder saldo")
    void devePriorizarValidacaoDeDataSobreSaldo_quandoAtualizarLancamentoAbertoComDataFuturaESaldoNegativo() {
        // Arrange
        Lancamento aberto = umaEntrada().comData(HOJE).comValor("100.00").build();
        LancamentoRequest dadosComDataFuturaESaldoNegativo = umaSaidaRequest()
                .comData(HOJE.plusDays(1))
                .comValor("500.00")
                .build();
        when(repository.findById(1L)).thenReturn(Optional.of(aberto));

        // Act & Assert
        assertThatThrownBy(() -> service.atualizar(1L, dadosComDataFuturaESaldoNegativo))
                .isInstanceOf(DadosInvalidosException.class);

        verify(repository, never()).somarPorTipo(any());
        verify(repository, never()).save(any());
    }

    // ------------------------------------------------------------------ exclusão (RF-05)

    @Test
    @DisplayName("RF-05 / RN-04 / RN-05: deve excluir entrada com exatamente 30 dias quando saldo final for zero")
    void deveExcluirEntrada_quandoComExatamente30DiasESaldoResultanteForZero() {
        // Arrange
        Lancamento entrada = umaEntrada().comData(HOJE.minusDays(30)).comValor("100.00").build();
        when(repository.findById(1L)).thenReturn(Optional.of(entrada));
        stubSaldo("100.00", "0.00");

        // Act
        service.excluir(1L);

        // Assert
        verify(repository).delete(entrada);
    }

    @Test
    @DisplayName("RN-05: deve recusar exclusão quando lançamento tiver 31 dias")
    void deveRecusarExclusao_quandoLancamentoTiver31Dias() {
        // Arrange
        Lancamento fechado = umaSaida().comData(HOJE.minusDays(31)).build();
        when(repository.findById(1L)).thenReturn(Optional.of(fechado));

        // Act & Assert
        assertThatThrownBy(() -> service.excluir(1L))
                .isInstanceOf(LancamentoFechadoException.class);

        verify(repository, never()).delete(any(Lancamento.class));
    }

    @Test
    @DisplayName("RN-04: deve recusar exclusão de entrada que sustenta saídas existentes")
    void deveRecusarExclusaoDeEntrada_quandoSustentaSaidasExistentes() {
        // Arrange
        Lancamento entrada = umaEntrada().comValor("100.00").build();
        when(repository.findById(1L)).thenReturn(Optional.of(entrada));
        stubSaldo("100.00", "0.01");

        // Act & Assert
        assertThatThrownBy(() -> service.excluir(1L))
                .isInstanceOf(SaldoInsuficienteException.class);

        verify(repository, never()).delete(any(Lancamento.class));
    }

    @Test
    @DisplayName("RF-05 / RN-04: deve permitir exclusão de saída dentro da janela")
    void devePermitirExclusaoDeSaida_quandoDentroDaJanela() {
        // Arrange
        Lancamento saida = umaSaida().comValor("50.00").build();
        when(repository.findById(1L)).thenReturn(Optional.of(saida));
        stubSaldo("50.00", "50.00");

        // Act
        service.excluir(1L);

        // Assert
        verify(repository).delete(saida);
    }

    @Test
    @DisplayName("RF-05 / RN-05 / RN-04: na exclusão, janela de edição deve preceder verificação de saldo")
    void devePriorizarJanelaDeEdicaoSobreSaldo_quandoExcluirEntradaFechadaQueSustentaSaidas() {
        // Arrange
        Lancamento entradaFechada = umaEntrada().comData(HOJE.minusDays(31)).comValor("100.00").build();
        when(repository.findById(1L)).thenReturn(Optional.of(entradaFechada));

        // Act & Assert
        assertThatThrownBy(() -> service.excluir(1L))
                .isInstanceOf(LancamentoFechadoException.class);

        verify(repository, never()).somarPorTipo(any());
        verify(repository, never()).delete(any(Lancamento.class));
    }

    @Test
    @DisplayName("RF-05: deve lançar LancamentoNaoEncontradoException ao excluir id inexistente")
    void deveLancarNaoEncontrado_quandoExcluirIdInexistente() {
        // Arrange
        when(repository.findById(999L)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> service.excluir(999L))
                .isInstanceOf(LancamentoNaoEncontradoException.class);

        verify(repository, never()).delete(any(Lancamento.class));
    }

    // ------------------------------------------------------------------ listagem (RF-02 / RN-07)

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("RF-02 / RN-07: deve usar página 0, tamanho 10 e ordenação por data DESC e id DESC por padrão")
    void deveListarComPaginacaoPadraoEOrdenacaoDecrescentePorDataEId_quandoPaginaETamanhoNulos() {
        // Arrange
        Page<Lancamento> paginaEsperada = new PageImpl<>(List.of(umaEntrada().build()));
        when(repository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(paginaEsperada);

        // Act
        Page<Lancamento> resultado = service.listar(FiltroLancamentos.vazio(), null, null);

        // Assert
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(any(Specification.class), captor.capture());
        Pageable pageable = captor.getValue();

        assertThat(resultado).isSameAs(paginaEsperada);
        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(10);
        assertThat(pageable.getSort()).containsExactly(
                Sort.Order.desc("data"),
                Sort.Order.desc("id"));
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("RN-07: deve aceitar tamanhos limite de página 1 e 50")
    void deveAceitarTamanhosLimiteDePagina_quandoUmECinquenta() {
        // Arrange
        when(repository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        // Act
        service.listar(FiltroLancamentos.vazio(), 0, 1);
        service.listar(FiltroLancamentos.vazio(), 2, 50);

        // Assert
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(repository, org.mockito.Mockito.times(2)).findAll(any(Specification.class), captor.capture());

        assertThat(captor.getAllValues().get(0).getPageSize()).isEqualTo(1);
        assertThat(captor.getAllValues().get(1).getPageNumber()).isEqualTo(2);
        assertThat(captor.getAllValues().get(1).getPageSize()).isEqualTo(50);
    }

    @ParameterizedTest
    @CsvSource({
            "-1, 10",
            "0, 0",
            "0, 51"
    })
    @DisplayName("RN-07: deve recusar página negativa ou tamanho fora do intervalo de 1 a 50")
    void deveRecusarParametrosDePaginacaoInvalidos(int pagina, int tamanho) {
        // Act & Assert
        assertThatThrownBy(() -> service.listar(FiltroLancamentos.vazio(), pagina, tamanho))
                .isInstanceOf(RequisicaoInvalidaException.class);

        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("RF-02: deve recusar listagem quando dataInicio for posterior a dataFim")
    void deveRecusarListagem_quandoDataInicioForPosteriorADataFim() {
        // Arrange
        var filtro = new FiltroLancamentos(null, null, HOJE, HOJE.minusDays(1));

        // Act & Assert
        assertThatThrownBy(() -> service.listar(filtro, 0, 10))
                .isInstanceOf(RequisicaoInvalidaException.class)
                .hasMessageContaining("dataInicio");

        verifyNoInteractions(repository);
    }

    // ------------------------------------------------------------------ resumo (RF-06 / RN-06)

    @Test
    @DisplayName("RF-06 / RN-06: deve calcular resumo com precisão BigDecimal e ordenar categorias alfabeticamente")
    void deveCalcularResumoComPrecisaoBigDecimalEOrdenarCategoriasAlfabeticamente() {
        // Arrange
        when(repository.totaisPorCategoriaETipo(null, null)).thenReturn(List.of(
                new TotalPorCategoriaETipo(Categoria.VENDAS, TipoLancamento.SAIDA, new BigDecimal("0.10")),
                new TotalPorCategoriaETipo(Categoria.SALARIO, TipoLancamento.ENTRADA, new BigDecimal("0.20")),
                new TotalPorCategoriaETipo(Categoria.ALIMENTACAO, TipoLancamento.SAIDA, new BigDecimal("0.05")),
                new TotalPorCategoriaETipo(Categoria.ALIMENTACAO, TipoLancamento.ENTRADA, new BigDecimal("0.10"))));

        // Act
        ResumoResponse resumo = service.resumo(null, null);

        // Assert
        assertThat(resumo.totalEntradas()).isEqualTo(new BigDecimal("0.30"));
        assertThat(resumo.totalSaidas()).isEqualTo(new BigDecimal("0.15"));
        assertThat(resumo.saldo()).isEqualTo(new BigDecimal("0.15"));
        assertThat(resumo.porCategoria()).containsExactly(
                new TotalCategoria(Categoria.ALIMENTACAO, new BigDecimal("0.10"), new BigDecimal("0.05")),
                new TotalCategoria(Categoria.SALARIO, new BigDecimal("0.20"), new BigDecimal("0.00")),
                new TotalCategoria(Categoria.VENDAS, new BigDecimal("0.00"), new BigDecimal("0.10")));
    }

    @Test
    @DisplayName("RF-06 / RN-06: deve retornar resumo zerado e lista de categorias vazia quando não houver movimento")
    void deveRetornarResumoZeradoEListaVazia_quandoNaoHouverLancamentos() {
        // Arrange
        when(repository.totaisPorCategoriaETipo(HOJE.minusDays(7), HOJE)).thenReturn(List.of());

        // Act
        ResumoResponse resumo = service.resumo(HOJE.minusDays(7), HOJE);

        // Assert
        assertThat(resumo.totalEntradas()).isEqualTo(new BigDecimal("0.00"));
        assertThat(resumo.totalSaidas()).isEqualTo(new BigDecimal("0.00"));
        assertThat(resumo.saldo()).isEqualTo(new BigDecimal("0.00"));
        assertThat(resumo.porCategoria()).isEmpty();
    }

    @Test
    @DisplayName("RF-06: deve recusar resumo quando dataInicio for posterior a dataFim")
    void deveRecusarResumo_quandoDataInicioForPosteriorADataFim() {
        // Act & Assert
        assertThatThrownBy(() -> service.resumo(HOJE, HOJE.minusDays(1)))
                .isInstanceOf(RequisicaoInvalidaException.class)
                .hasMessageContaining("dataInicio");

        verifyNoInteractions(repository);
    }
}
