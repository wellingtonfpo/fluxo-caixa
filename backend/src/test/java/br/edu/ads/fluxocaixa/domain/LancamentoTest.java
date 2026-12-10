package br.edu.ads.fluxocaixa.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import br.edu.ads.fluxocaixa.support.LancamentoMother;

/** T1: regras da entidade (efeito no saldo e atualização), sem Spring. */
class LancamentoTest {

    private static final LocalDate DATA = LocalDate.of(2026, 12, 5);

    @Test
    @DisplayName("RN-04: entrada soma o valor ao saldo")
    void deveSomarValor_quandoEntrada() {
        var entrada = LancamentoMother.lancamento(TipoLancamento.ENTRADA, "100.50", DATA);

        assertThat(entrada.efeitoNoSaldo()).isEqualByComparingTo("100.50");
    }

    @Test
    @DisplayName("RN-04: saída subtrai o valor do saldo")
    void deveSubtrairValor_quandoSaida() {
        var saida = LancamentoMother.lancamento(TipoLancamento.SAIDA, "100.50", DATA);

        assertThat(saida.efeitoNoSaldo()).isEqualByComparingTo("-100.50");
    }

    @Test
    @DisplayName("RF-04: atualizar altera os campos editáveis e preserva id e criadoEm")
    void deveAtualizarCampos_ePreservarIdECriadoEm() {
        var lancamento = LancamentoMother.comId(
                LancamentoMother.lancamento(TipoLancamento.ENTRADA, "10.00", DATA), 7L);

        lancamento.atualizar("Nova descrição", new BigDecimal("20.00"), TipoLancamento.SAIDA,
                Categoria.LAZER, DATA.minusDays(1));

        assertThat(lancamento.getId()).isEqualTo(7L);
        assertThat(lancamento.getCriadoEm()).isEqualTo(LancamentoMother.CRIADO_EM);
        assertThat(lancamento.getDescricao()).isEqualTo("Nova descrição");
        assertThat(lancamento.getCategoria()).isEqualTo(Categoria.LAZER);
        assertThat(lancamento.getData()).isEqualTo(DATA.minusDays(1));
        assertThat(lancamento.efeitoNoSaldo()).isEqualByComparingTo("-20.00");
    }
}
