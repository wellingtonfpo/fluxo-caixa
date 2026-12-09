package br.edu.ads.fluxocaixa.service;

import static br.edu.ads.fluxocaixa.util.LancamentoBuilder.umLancamentoSalvo;
import static br.edu.ads.fluxocaixa.util.LancamentoRequestBuilder.umLancamento;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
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
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 9);
    private static final Clock CLOCK = Clock.fixed(HOJE.atTime(12, 0).atZone(FUSO).toInstant(), FUSO);

    @Mock
    private LancamentoRepository repository;

    private LancamentoService service;

    @BeforeEach
    void criarService() {
        service = new LancamentoService(repository, CLOCK);
    }

    private void saldoAtualDe(String entradas, String saidas) {
        when(repository.somarPorTipo(TipoLancamento.ENTRADA)).thenReturn(new BigDecimal(entradas));
        when(repository.somarPorTipo(TipoLancamento.SAIDA)).thenReturn(new BigDecimal(saidas));
    }

    private void saveDevolveOProprioArgumento() {
        when(repository.save(any())).thenAnswer(invocacao -> invocacao.getArgument(0));
    }

    static Stream<LocalDate> datasValidas() {
        return Stream.of(HOJE, HOJE.minusDays(1), LocalDate.of(2000, 1, 1));
    }

    @ParameterizedTest(name = "data {0} é aceita")
    @MethodSource("datasValidas")
    @DisplayName("RN-03: aceita data de hoje, de ontem e o limite mínimo 2000-01-01")
    void deveCriarLancamento_quandoDataEstaDentroDoPermitido(LocalDate data) {
        saldoAtualDe("0.00", "0.00");
        saveDevolveOProprioArgumento();
        LancamentoRequest request = umLancamento().entrada().naData(data).build();

        service.criar(request);

        ArgumentCaptor<Lancamento> salvo = ArgumentCaptor.forClass(Lancamento.class);
        verify(repository).save(salvo.capture());
        assertThat(salvo.getValue().getData()).isEqualTo(data);
    }

    @Test
    @DisplayName("RN-03: recusa data de amanhã (futura) e não salva nada")
    void deveRecusarLancamento_quandoDataEhFutura() {
        LancamentoRequest request = umLancamento().naData(HOJE.plusDays(1)).build();

        assertThatThrownBy(() -> service.criar(request))
                .isInstanceOf(DadosInvalidosException.class)
                .satisfies(erro -> {
                    var campo = ((DadosInvalidosException) erro).getErros().get(0);
                    assertThat(campo.campo()).isEqualTo("data");
                    assertThat(campo.mensagem()).isEqualTo("não pode ser futura");
                });
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("RN-03: recusa data anterior a 2000-01-01 (1999-12-31) e não salva nada")
    void deveRecusarLancamento_quandoDataEhAnteriorA2000() {
        LancamentoRequest request = umLancamento().naData(LocalDate.of(1999, 12, 31)).build();

        assertThatThrownBy(() -> service.criar(request))
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessage("Dados inválidos.");
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("RN-04: aceita saída que deixa o saldo exatamente em zero")
    void deveAceitarSaida_quandoSaldoFicaExatamenteZero() {
        saldoAtualDe("100.00", "0.00");
        saveDevolveOProprioArgumento();
        LancamentoRequest request = umLancamento().saida().comValor("100.00").naData(HOJE).build();

        service.criar(request);

        ArgumentCaptor<Lancamento> salvo = ArgumentCaptor.forClass(Lancamento.class);
        verify(repository).save(salvo.capture());
        assertThat(salvo.getValue().getValor()).isEqualByComparingTo("100.00");
    }

    @Test
    @DisplayName("RN-04: recusa saída que deixaria o saldo em -0,01")
    void deveRecusarSaida_quandoSaldoFicariaNegativo() {
        saldoAtualDe("100.00", "0.00");
        LancamentoRequest request = umLancamento().saida().comValor("100.01").naData(HOJE).build();

        assertThatThrownBy(() -> service.criar(request)).isInstanceOf(SaldoInsuficienteException.class);
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("RN-04: recusa edição que troca uma entrada por saída e deixaria o saldo negativo")
    void deveRecusarEdicao_quandoTrocaDeTipoDeixariaSaldoNegativo() {
        Lancamento existente = umLancamentoSalvo().comId(1L).entrada("50.00").naData(HOJE.minusDays(5)).build();
        when(repository.findById(1L)).thenReturn(Optional.of(existente));
        saldoAtualDe("60.00", "0.00");
        LancamentoRequest edicao = umLancamento().saida().comValor("50.00").naData(HOJE).build();

        assertThatThrownBy(() -> service.atualizar(1L, edicao)).isInstanceOf(SaldoInsuficienteException.class);
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("RN-04: recusa exclusão da entrada que sustenta as saídas")
    void deveRecusarExclusao_quandoEntradaSustentaAsSaidas() {
        Lancamento entrada = umLancamentoSalvo().comId(1L).entrada("100.00").naData(HOJE.minusDays(2)).build();
        when(repository.findById(1L)).thenReturn(Optional.of(entrada));
        saldoAtualDe("100.00", "80.00");

        assertThatThrownBy(() -> service.excluir(1L)).isInstanceOf(SaldoInsuficienteException.class);
        verify(repository, never()).delete(any(Lancamento.class));
    }

    @Test
    @DisplayName("RN-05: lançamento com exatamente 30 dias ainda pode ser editado")
    void devePermitirEdicao_quandoLancamentoTemExatamente30Dias() {
        Lancamento existente = umLancamentoSalvo().comId(1L).entrada("100.00").naData(HOJE.minusDays(30)).build();
        when(repository.findById(1L)).thenReturn(Optional.of(existente));
        saldoAtualDe("100.00", "0.00");
        saveDevolveOProprioArgumento();
        LancamentoRequest edicao = umLancamento().entrada().comDescricao("Salário corrigido")
                .comValor("120.00").naData(HOJE.minusDays(30)).build();

        service.atualizar(1L, edicao);

        verify(repository).save(existente);
    }

    @Test
    @DisplayName("RN-05: lançamento com 31 dias está fechado e não pode ser editado")
    void deveRecusarEdicao_quandoLancamentoTem31Dias() {
        Lancamento existente = umLancamentoSalvo().comId(1L).entrada("100.00").naData(HOJE.minusDays(31)).build();
        when(repository.findById(1L)).thenReturn(Optional.of(existente));
        LancamentoRequest edicao = umLancamento().entrada().naData(HOJE).build();

        assertThatThrownBy(() -> service.atualizar(1L, edicao)).isInstanceOf(LancamentoFechadoException.class);
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("RN-06: resumo soma BigDecimal sem erro de arredondamento (0,10 + 0,20 = 0,30)")
    void deveSomarSemErroDeArredondamento_quandoValoresSaoDecimais() {
        when(repository.totaisPorCategoriaETipo(null, null)).thenReturn(List.of(
                new TotalPorCategoriaETipo(Categoria.VENDAS, TipoLancamento.ENTRADA, new BigDecimal("0.10")),
                new TotalPorCategoriaETipo(Categoria.SALARIO, TipoLancamento.ENTRADA, new BigDecimal("0.20"))));

        ResumoResponse resumo = service.resumo(null, null);

        assertThat(resumo.totalEntradas()).isEqualTo(new BigDecimal("0.30"));
    }

    @Test
    @DisplayName("RN-06: resumo lista as categorias em ordem alfabética")
    void deveListarCategoriasEmOrdemAlfabetica() {
        when(repository.totaisPorCategoriaETipo(null, null)).thenReturn(List.of(
                new TotalPorCategoriaETipo(Categoria.SALARIO, TipoLancamento.ENTRADA, new BigDecimal("3500.00")),
                new TotalPorCategoriaETipo(Categoria.MORADIA, TipoLancamento.SAIDA, new BigDecimal("1200.50")),
                new TotalPorCategoriaETipo(Categoria.ALIMENTACAO, TipoLancamento.SAIDA, new BigDecimal("300.00"))));

        ResumoResponse resumo = service.resumo(null, null);

        assertThat(resumo.porCategoria())
                .extracting(TotalCategoria::categoria)
                .containsExactly(Categoria.ALIMENTACAO, Categoria.MORADIA, Categoria.SALARIO);
    }

    @Test
    @DisplayName("RN-06: resumo sem lançamentos devolve totais zerados e nenhuma categoria")
    void deveDevolverResumoZerado_quandoNaoHaLancamentos() {
        when(repository.totaisPorCategoriaETipo(null, null)).thenReturn(List.of());

        ResumoResponse resumo = service.resumo(null, null);

        BigDecimal zero = new BigDecimal("0.00");
        assertThat(resumo).isEqualTo(new ResumoResponse(zero, zero, zero, List.of()));
    }

    @Test
    @DisplayName("RF-01: salva a descrição aparada, o valor com 2 casas e o criadoEm do Clock")
    void deveSalvarDadosNormalizados_quandoCriarLancamento() {
        saldoAtualDe("0.00", "0.00");
        saveDevolveOProprioArgumento();
        LancamentoRequest request = umLancamento().entrada().comDescricao("  Mercado  ")
                .comValor("10.5").naData(HOJE).build();

        service.criar(request);

        ArgumentCaptor<Lancamento> salvo = ArgumentCaptor.forClass(Lancamento.class);
        verify(repository).save(salvo.capture());
        assertThat(salvo.getValue())
                .extracting(Lancamento::getDescricao, Lancamento::getValor, Lancamento::getCriadoEm)
                .containsExactly("Mercado", new BigDecimal("10.50"), Instant.now(CLOCK));
    }

    @Test
    @DisplayName("RF-03: buscar id inexistente lança LancamentoNaoEncontradoException")
    void deveLancarNaoEncontrado_quandoBuscarIdInexistente() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.buscar(99L)).isInstanceOf(LancamentoNaoEncontradoException.class);
    }

    @Test
    @DisplayName("RF-04: atualizar id inexistente lança LancamentoNaoEncontradoException e não salva")
    void deveLancarNaoEncontrado_quandoAtualizarIdInexistente() {
        when(repository.findById(99L)).thenReturn(Optional.empty());
        LancamentoRequest edicao = umLancamento().naData(HOJE).build();

        assertThatThrownBy(() -> service.atualizar(99L, edicao))
                .isInstanceOf(LancamentoNaoEncontradoException.class);
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("RN-05: lançamento com 31 dias está fechado e não pode ser excluído")
    void deveRecusarExclusao_quandoLancamentoTem31Dias() {
        Lancamento existente = umLancamentoSalvo().comId(1L).saida("10.00").naData(HOJE.minusDays(31)).build();
        when(repository.findById(1L)).thenReturn(Optional.of(existente));

        assertThatThrownBy(() -> service.excluir(1L)).isInstanceOf(LancamentoFechadoException.class);
        verify(repository, never()).delete(any(Lancamento.class));
    }

    @Test
    @DisplayName("RN-05: com lançamento fechado e data futura ao mesmo tempo, vale LANCAMENTO_FECHADO")
    void deveLancarLancamentoFechado_quandoTambemHaDataFutura() {
        Lancamento existente = umLancamentoSalvo().comId(1L).entrada("100.00").naData(HOJE.minusDays(31)).build();
        when(repository.findById(1L)).thenReturn(Optional.of(existente));
        LancamentoRequest edicao = umLancamento().entrada().naData(HOJE.plusDays(1)).build();

        assertThatThrownBy(() -> service.atualizar(1L, edicao)).isInstanceOf(LancamentoFechadoException.class);
    }

    @Test
    @DisplayName("RN-05: a janela vale para a data antiga; a nova data só precisa respeitar RN-03")
    void devePermitirNovaDataAntiga_quandoLancamentoExistenteEstaAberto() {
        Lancamento existente = umLancamentoSalvo().comId(1L).entrada("100.00").naData(HOJE.minusDays(5)).build();
        when(repository.findById(1L)).thenReturn(Optional.of(existente));
        saldoAtualDe("100.00", "0.00");
        saveDevolveOProprioArgumento();
        LancamentoRequest edicao = umLancamento().entrada().comValor("100.00").naData(HOJE.minusDays(60)).build();

        service.atualizar(1L, edicao);

        ArgumentCaptor<Lancamento> salvo = ArgumentCaptor.forClass(Lancamento.class);
        verify(repository).save(salvo.capture());
        assertThat(salvo.getValue().getData()).isEqualTo(HOJE.minusDays(60));
    }

    @Test
    @DisplayName("RN-07: listagem sem page e size usa página 0, tamanho 10 e ordem por data e id decrescentes")
    @SuppressWarnings("unchecked")
    void deveUsarPaginacaoEOrdemPadrao_quandoListarSemParametros() {
        when(repository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        service.listar(FiltroLancamentos.vazio(), null, null);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue()).isEqualTo(
                PageRequest.of(0, 10, Sort.by(Sort.Order.desc("data"), Sort.Order.desc("id"))));
    }

    @ParameterizedTest(name = "tamanho de página {0} é recusado")
    @ValueSource(ints = { 0, 51 })
    @DisplayName("RN-07: tamanho de página fora de 1 a 50 é recusado")
    void deveRecusarListagem_quandoTamanhoForaDoLimite(int tamanho) {
        assertThatThrownBy(() -> service.listar(FiltroLancamentos.vazio(), 0, tamanho))
                .isInstanceOf(RequisicaoInvalidaException.class);
    }

    @Test
    @DisplayName("RF-02: listagem com dataInicio posterior a dataFim é recusada")
    void deveRecusarListagem_quandoDataInicioPosteriorADataFim() {
        FiltroLancamentos filtro = new FiltroLancamentos(null, null, HOJE, HOJE.minusDays(1));

        assertThatThrownBy(() -> service.listar(filtro, 0, 10)).isInstanceOf(RequisicaoInvalidaException.class);
    }
}
