package br.edu.ads.fluxocaixa.domain;

import static br.edu.ads.fluxocaixa.support.LancamentoBuilder.umaEntrada;
import static br.edu.ads.fluxocaixa.support.LancamentoBuilder.umaSaida;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import br.edu.ads.fluxocaixa.support.RelogioFixo;

/** T1 – comportamento da entidade (sem getters triviais). */
class LancamentoTest {

    @Test
    @DisplayName("RN-04: entrada soma ao saldo")
    void deveSomarAoSaldo_quandoEntrada() {
        Lancamento entrada = umaEntrada("150.25").build();

        assertThat(entrada.efeitoNoSaldo()).isEqualByComparingTo("150.25");
    }

    @Test
    @DisplayName("RN-04: saída subtrai do saldo")
    void deveSubtrairDoSaldo_quandoSaida() {
        Lancamento saida = umaSaida("80.10").build();

        assertThat(saida.efeitoNoSaldo()).isEqualByComparingTo("-80.10");
    }

    @Test
    @DisplayName("RF-04: atualizar troca os dados editáveis e preserva id e criadoEm")
    void devePreservarIdECriadoEm_quandoAtualizado() {
        Lancamento l = umaEntrada("10.00").comId(7L).build();
        var criadoEmOriginal = l.getCriadoEm();

        l.atualizar("Conta de luz", new BigDecimal("55.00"), TipoLancamento.SAIDA, Categoria.MORADIA,
                LocalDate.of(2026, 12, 1));

        assertThat(l.getId()).isEqualTo(7L);
        assertThat(l.getCriadoEm()).isEqualTo(criadoEmOriginal).isEqualTo(RelogioFixo.INSTANTE);
        assertThat(l.getDescricao()).isEqualTo("Conta de luz");
        assertThat(l.getTipo()).isEqualTo(TipoLancamento.SAIDA);
        assertThat(l.efeitoNoSaldo()).isEqualByComparingTo("-55.00");
    }
}
