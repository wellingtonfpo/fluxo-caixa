package br.edu.ads.fluxocaixa.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.Lancamento;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;
import br.edu.ads.fluxocaixa.dto.ResumoResponse;
import br.edu.ads.fluxocaixa.dto.ResumoResponse.TotalCategoria;
import br.edu.ads.fluxocaixa.exception.RequisicaoInvalidaException;
import br.edu.ads.fluxocaixa.repository.LancamentoRepository;
import br.edu.ads.fluxocaixa.repository.TotalPorCategoriaETipo;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.STRICT_STUBS)
class LancamentoResumoTest {

    @Mock
    private LancamentoRepository repository;

    private LancamentoService service;

    @BeforeEach
    void configurarServicoComRelogioFixo() {
        var clock = Clock.fixed(Instant.parse("2026-12-09T02:30:00Z"), ZoneId.of("America/Sao_Paulo"));
        service = new LancamentoService(repository, clock);
    }

    private static TotalPorCategoriaETipo agregado(Categoria categoria, TipoLancamento tipo, String valor) {
        return new TotalPorCategoriaETipo(categoria, tipo, new BigDecimal(valor));
    }

    private static void verificarMoeda(BigDecimal valor, String esperado) {
        assertThat(valor).isEqualByComparingTo(new BigDecimal(esperado));
        assertThat(valor.scale()).isEqualTo(2);
    }

    private static void verificarTotais(ResumoResponse resumo, String entradas, String saidas, String saldo) {
        verificarMoeda(resumo.totalEntradas(), entradas);
        verificarMoeda(resumo.totalSaidas(), saidas);
        verificarMoeda(resumo.saldo(), saldo);
    }

    private void verificarConsultaSemEscrita(LocalDate inicio, LocalDate fim) {
        verify(repository).totaisPorCategoriaETipo(inicio, fim);
        verify(repository, never()).save(any(Lancamento.class));
        verify(repository, never()).delete(any(Lancamento.class));
        verifyNoMoreInteractions(repository);
    }

    @Test
    @DisplayName("R01 | RF-06 | RN-06: retorna totais zerados sem lancamentos")
    void deveRetornarResumoZeradoSemLancamentos() {
        // Arrange
        when(repository.totaisPorCategoriaETipo(null, null)).thenReturn(List.of());

        // Act
        var resumo = service.resumo(null, null);

        // Assert
        verificarTotais(resumo, "0.00", "0.00", "0.00");
        assertThat(resumo.porCategoria()).isEmpty();
        verificarConsultaSemEscrita(null, null);
    }

    @Test
    @DisplayName("R02 | RF-06 | RN-06: preserva precisao e escala decimal")
    void deveSomarDecimaisComPrecisaoEEscalaMonetaria() {
        // Arrange
        when(repository.totaisPorCategoriaETipo(null, null)).thenReturn(List.of(
                agregado(Categoria.SALARIO, TipoLancamento.ENTRADA, "0.10"),
                agregado(Categoria.VENDAS, TipoLancamento.ENTRADA, "0.20"),
                agregado(Categoria.MORADIA, TipoLancamento.SAIDA, "0.10")));

        // Act
        var resumo = service.resumo(null, null);

        // Assert
        verificarTotais(resumo, "0.30", "0.10", "0.20");
        assertThat(resumo.porCategoria()).containsExactly(
                new TotalCategoria(Categoria.MORADIA, new BigDecimal("0.00"), new BigDecimal("0.10")),
                new TotalCategoria(Categoria.SALARIO, new BigDecimal("0.10"), new BigDecimal("0.00")),
                new TotalCategoria(Categoria.VENDAS, new BigDecimal("0.20"), new BigDecimal("0.00")));
        verificarConsultaSemEscrita(null, null);
    }

    @Test
    @DisplayName("R03 | RF-06 | RN-06: agrupa tipos e ordena apenas categorias com movimento")
    void deveAgruparTiposEOrdenarCategoriasComMovimento() {
        // Arrange
        // A ordem do enum tambem difere da alfabetica: SALARIO vem antes de ALIMENTACAO.
        when(repository.totaisPorCategoriaETipo(null, null)).thenReturn(List.of(
                agregado(Categoria.SALARIO, TipoLancamento.ENTRADA, "100.00"),
                agregado(Categoria.MORADIA, TipoLancamento.SAIDA, "20.00"),
                agregado(Categoria.ALIMENTACAO, TipoLancamento.ENTRADA, "10.00"),
                agregado(Categoria.ALIMENTACAO, TipoLancamento.SAIDA, "5.00")));

        // Act
        var resumo = service.resumo(null, null);

        // Assert
        verificarTotais(resumo, "110.00", "25.00", "85.00");
        // Igualdade dos records confere valores e escala; containsExactly impede extras e duplicatas.
        assertThat(resumo.porCategoria()).containsExactly(
                new TotalCategoria(Categoria.ALIMENTACAO, new BigDecimal("10.00"), new BigDecimal("5.00")),
                new TotalCategoria(Categoria.MORADIA, new BigDecimal("0.00"), new BigDecimal("20.00")),
                new TotalCategoria(Categoria.SALARIO, new BigDecimal("100.00"), new BigDecimal("0.00")));
        verificarConsultaSemEscrita(null, null);
    }

    @Test
    @DisplayName("R04 | RF-06 | RN-06: permite saldo negativo no periodo filtrado")
    void deveApresentarSaldoNegativoNoPeriodoFiltrado() {
        // Arrange
        var inicio = LocalDate.of(2026, 12, 1);
        var fim = LocalDate.of(2026, 12, 8);
        when(repository.totaisPorCategoriaETipo(inicio, fim)).thenReturn(List.of(
                agregado(Categoria.SALARIO, TipoLancamento.ENTRADA, "10.00"),
                agregado(Categoria.MORADIA, TipoLancamento.SAIDA, "20.00")));

        // Act
        var resumo = service.resumo(inicio, fim);

        // Assert
        // RN-04 protege o saldo global nas escritas, nao o saldo de um recorte temporal.
        verificarTotais(resumo, "10.00", "20.00", "-10.00");
        verificarConsultaSemEscrita(inicio, fim);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"sem datas, ,", "somente inicio, 2026-12-01,",
            "somente fim, , 2026-12-08", "datas iguais, 2026-12-08, 2026-12-08",
            "intervalo crescente, 2026-12-01, 2026-12-08"})
    @DisplayName("R05 | RF-06: encaminha exatamente os limites opcionais do periodo")
    void deveEncaminharLimitesOpcionaisDoPeriodo(String cenario, LocalDate inicio, LocalDate fim) {
        // Arrange
        when(repository.totaisPorCategoriaETipo(inicio, fim)).thenReturn(List.of());

        // Act
        var resumo = service.resumo(inicio, fim);

        // Assert
        verificarTotais(resumo, "0.00", "0.00", "0.00");
        assertThat(resumo.porCategoria()).isEmpty();
        // Verifica delegacao dos limites, sem executar a filtragem SQL.
        verificarConsultaSemEscrita(inicio, fim);
    }

    @Test
    @DisplayName("R06 | RF-06: recusa periodo invertido sem consultar agregados")
    void deveRecusarPeriodoInvertidoNoResumo() {
        // Arrange
        var inicio = LocalDate.of(2026, 12, 8);
        var fim = LocalDate.of(2026, 12, 1);

        // Act / Assert
        assertThatThrownBy(() -> service.resumo(inicio, fim)).isInstanceOf(RequisicaoInvalidaException.class);
        verifyNoInteractions(repository);
    }
}
