package br.edu.ads.fluxocaixa.domain;

import static br.edu.ads.fluxocaixa.support.LancamentoTestData.HOJE;
import static br.edu.ads.fluxocaixa.support.LancamentoTestData.INSTANTE_FIXO;
import static br.edu.ads.fluxocaixa.support.LancamentoTestData.umaEntrada;
import static br.edu.ads.fluxocaixa.support.LancamentoTestData.umaSaida;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LancamentoTest {

    @Test
    @DisplayName("RF-01 / RN-04: efeitoNoSaldo deve retornar valor positivo quando o lançamento for entrada")
    void deveRetornarValorPositivoNoEfeitoNoSaldo_quandoLancamentoForEntrada() {
        // Arrange
        Lancamento entrada = umaEntrada().comValor("250.50").build();

        // Act
        BigDecimal efeito = entrada.efeitoNoSaldo();

        // Assert
        assertThat(efeito).isEqualByComparingTo("250.50");
    }

    @Test
    @DisplayName("RF-01 / RN-04: efeitoNoSaldo deve retornar valor negativo quando o lançamento for saída")
    void deveRetornarValorNegativoNoEfeitoNoSaldo_quandoLancamentoForSaida() {
        // Arrange
        Lancamento saida = umaSaida().comValor("175.25").build();

        // Act
        BigDecimal efeito = saida.efeitoNoSaldo();

        // Assert
        assertThat(efeito).isEqualByComparingTo("-175.25");
    }

    @Test
    @DisplayName("RF-04: atualizar deve alterar os campos editáveis preservando criadoEm")
    void deveAtualizarCamposEditaveisPreservandoCriadoEm_quandoAtualizarForChamado() {
        // Arrange
        Lancamento lancamento = umaEntrada().build();
        LocalDate novaData = HOJE.minusDays(5);

        // Act
        lancamento.atualizar(
                "Compra de supermercado",
                new BigDecimal("420.90"),
                TipoLancamento.SAIDA,
                Categoria.ALIMENTACAO,
                novaData);

        // Assert
        assertThat(lancamento.getDescricao()).isEqualTo("Compra de supermercado");
        assertThat(lancamento.getValor()).isEqualByComparingTo("420.90");
        assertThat(lancamento.getTipo()).isEqualTo(TipoLancamento.SAIDA);
        assertThat(lancamento.getCategoria()).isEqualTo(Categoria.ALIMENTACAO);
        assertThat(lancamento.getData()).isEqualTo(novaData);
        assertThat(lancamento.getCriadoEm()).isEqualTo(INSTANTE_FIXO);
    }
}
