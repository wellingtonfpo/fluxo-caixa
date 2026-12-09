package br.edu.ads.fluxocaixa.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import br.edu.ads.fluxocaixa.support.LancamentoFixtures;

class LancamentoTest {

    @ParameterizedTest
    @CsvSource({"ENTRADA, 10.25", "SAIDA, -10.25"})
    @DisplayName("E01 | RF-01/RF-04/RF-05 | RN-04: aplica sinal ao efeito no saldo")
    void deveAplicarSinalAoEfeitoNoSaldo(TipoLancamento tipo, String efeitoEsperado) {
        // Arrange
        var lancamento = LancamentoFixtures.lancamento(tipo);

        // Act
        BigDecimal efeito = lancamento.efeitoNoSaldo();

        // Assert
        assertThat(efeito).isEqualByComparingTo(new BigDecimal(efeitoEsperado));
    }

    @Test
    @DisplayName("E02 | RF-04 | modelo: atualiza dados preservando id e criadoEm")
    void deveAtualizarDadosEditaveisPreservandoIdentidadeECriacao() throws ReflectiveOperationException {
        // Arrange
        var lancamento = LancamentoFixtures.lancamentoComId(7L);
        var novaData = LocalDate.of(2026, 12, 7);

        // Act
        lancamento.atualizar("Conta de luz", new BigDecimal("20.50"), TipoLancamento.SAIDA,
                Categoria.MORADIA, novaData);

        // Assert
        assertThat(lancamento.getDescricao()).isEqualTo("Conta de luz");
        assertThat(lancamento.getValor()).isEqualByComparingTo("20.50");
        assertThat(lancamento.getTipo()).isEqualTo(TipoLancamento.SAIDA);
        assertThat(lancamento.getCategoria()).isEqualTo(Categoria.MORADIA);
        assertThat(lancamento.getData()).isEqualTo(novaData);
        assertThat(lancamento.getId()).isEqualTo(7L);
        assertThat(lancamento.getCriadoEm()).isEqualTo(LancamentoFixtures.CRIADO_EM);
    }
}
