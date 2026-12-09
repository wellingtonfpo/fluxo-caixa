package br.edu.ads.fluxocaixa.e2e;

import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.support.ui.ExpectedConditions;

import static org.assertj.core.api.Assertions.assertThat;

class LancamentosE2ETest extends BaseE2ETest {

    @Test
    void deveRegistrarEntrada() {
        By mensagemListaVazia = By.xpath(
                "//p[normalize-space()='Nenhum lançamento encontrado.']"
        );

        String mensagem = esperar()
                .until(ExpectedConditions.visibilityOfElementLocated(mensagemListaVazia))
                .getText();

        assertThat(mensagem).isEqualTo("Nenhum lançamento encontrado.");

        new PaginaLancamentos().registrarEntrada(
                "Salário mensal", "350,50", ApiE2E.hoje().minusDays(1)
        );

        By descricaoNaTabela = By.xpath(
                "//table[@aria-label='Lançamentos']//td[normalize-space()='Salário mensal']"
        );
        String descricaoExibida = esperar()
                .until(ExpectedConditions.visibilityOfElementLocated(descricaoNaTabela))
                .getText();

        assertThat(descricaoExibida).isEqualTo("Salário mensal");

        By saldo = By.cssSelector("[data-testid='valor-saldo']");
        String saldoExibido = esperar().until(navegador -> {
            String valor = navegador.findElement(saldo).getText().replace('\u00a0', ' ');
            return valor.equals("R$ 350,50") ? valor : null;
        });

        assertThat(saldoExibido).isEqualTo("R$ 350,50");
    }
}