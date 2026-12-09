package br.edu.ads.fluxocaixa.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.Lancamento;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;
import br.edu.ads.fluxocaixa.dto.LancamentoRequest;
import br.edu.ads.fluxocaixa.exception.DadosInvalidosException;
import br.edu.ads.fluxocaixa.exception.LancamentoNaoEncontradoException;
import br.edu.ads.fluxocaixa.exception.SaldoInsuficienteException;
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
                "hoje, 2026-12-08, true",
                "ontem, 2026-12-07, true",
                "amanha, 2026-12-09, false",
                "antes do minimo, 1999-12-31, false",
                "minimo permitido, 2000-01-01, true"
        })
        @DisplayName("C02 | RF-01 | RN-03 e modelo: respeita limites de data em Sao Paulo")
        void deveValidarLimitesDaDataNoFusoDeSaoPaulo(String cenario, LocalDate data, boolean permitida) {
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
                assertThatThrownBy(() -> service.criar(request)).isInstanceOf(DadosInvalidosException.class);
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
            assertThatThrownBy(() -> service.criar(request)).isInstanceOf(DadosInvalidosException.class);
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
