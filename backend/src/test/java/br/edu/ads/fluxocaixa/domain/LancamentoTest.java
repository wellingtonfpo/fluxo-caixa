package br.edu.ads.fluxocaixa.domain;

import static br.edu.ads.fluxocaixa.util.LancamentoBuilder.umLancamentoSalvo;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LancamentoTest {

    @Test
    @DisplayName("RN-04: entrada soma o próprio valor ao saldo")
    void deveSomarAoSaldo_quandoLancamentoEhEntrada() {
        Lancamento entrada = umLancamentoSalvo().entrada("10.00").build();

        assertThat(entrada.efeitoNoSaldo()).isEqualByComparingTo("10.00");
    }

    @Test
    @DisplayName("RN-04: saída subtrai o próprio valor do saldo")
    void deveSubtrairDoSaldo_quandoLancamentoEhSaida() {
        Lancamento saida = umLancamentoSalvo().saida("10.00").build();

        assertThat(saida.efeitoNoSaldo()).isEqualByComparingTo("-10.00");
    }
}
