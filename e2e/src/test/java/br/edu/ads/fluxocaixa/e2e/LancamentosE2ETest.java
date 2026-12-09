package br.edu.ads.fluxocaixa.e2e;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.StaleElementReferenceException;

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

        new PaginaLancamentos().registrarLancamento(
                "Salário mensal", "350,50", "ENTRADA", "SALARIO",
                ApiE2E.hoje().minusDays(1)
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

    @Test
    void deveRegistrarSaida() {
        LocalDate data = ApiE2E.hoje().minusDays(1);

        ApiE2E.criarLancamento("Saldo inicial", "100.00", "ENTRADA", "SALARIO", data);
        driver.navigate().refresh();

        new PaginaLancamentos().registrarLancamento(
                "Compra do mês", "25,50", "SAIDA", "ALIMENTACAO", data
        );

        By linhaDaSaida = By.xpath(
                "//table[@aria-label='Lançamentos']//tr[td[normalize-space()='Compra do mês']]"
        );

        String linhaExibida = esperar()
                .until(ExpectedConditions.visibilityOfElementLocated(linhaDaSaida))
                .getText()
                .replace('\u00a0', ' ');

        assertThat(linhaExibida).contains("Saída", "-R$ 25,50");

        By saldo = By.cssSelector("[data-testid='valor-saldo']");
        String saldoExibido = esperar().until(navegador -> {
            String valor = navegador.findElement(saldo).getText().replace('\u00a0', ' ');
            return valor.equals("R$ 74,50") ? valor : null;
        });

        assertThat(saldoExibido).isEqualTo("R$ 74,50");
    }

    @Test
    void deveRecusarSaidaSemSaldo() {
        LocalDate data = ApiE2E.hoje().minusDays(1);
        ApiE2E.criarLancamento("Saldo inicial", "100.00", "ENTRADA", "SALARIO", data);
        driver.navigate().refresh();

        new PaginaLancamentos().registrarLancamento(
                "Saída acima do saldo", "100,01", "SAIDA", "ALIMENTACAO", data
        );

        By alerta = By.cssSelector("form[aria-label='Novo lançamento'] [role='alert']");
        String erro = esperar()
                .until(ExpectedConditions.visibilityOfElementLocated(alerta))
                .getText();

        assertThat(erro).isEqualTo("A operação deixaria o saldo negativo.");

        driver.navigate().refresh();

        By linhas = By.cssSelector("[data-testid='linha-lancamento']");
        var lancamentos = esperar()
                .until(ExpectedConditions.visibilityOfAllElementsLocatedBy(linhas));

        assertThat(lancamentos).hasSize(1);
        assertThat(lancamentos.getFirst().getText()).contains("Saldo inicial");

        By saldo = By.cssSelector("[data-testid='valor-saldo']");
        String saldoExibido = esperar()
                .until(ExpectedConditions.visibilityOfElementLocated(saldo))
                .getText()
                .replace('\u00a0', ' ');

        assertThat(saldoExibido).isEqualTo("R$ 100,00");
    }

    @Test
    void deveFiltrarPorTipoEPeriodoELimpar() {
        LocalDate dia = ApiE2E.hoje().minusDays(2);

        ApiE2E.criarLancamento("Receita do período", "100.00", "ENTRADA", "SALARIO", dia);
        ApiE2E.criarLancamento("Despesa antiga", "10.00", "SAIDA", "ALIMENTACAO", dia.minusDays(1));
        ApiE2E.criarLancamento("Despesa do período", "20.00", "SAIDA", "ALIMENTACAO", dia);
        ApiE2E.criarLancamento("Despesa recente", "5.00", "SAIDA", "ALIMENTACAO", dia.plusDays(1));
        driver.navigate().refresh();

        PaginaLancamentos pagina = new PaginaLancamentos();
        var listaCompleta = List.of(
                "Despesa recente", "Despesa do período", "Receita do período", "Despesa antiga"
        );
        conferirListaESaldo(listaCompleta, "R$ 65,00");

        pagina.filtrarPorTipo("SAIDA");
        conferirListaESaldo(
                List.of("Despesa recente", "Despesa do período", "Despesa antiga"),
                "R$ 65,00"
        );

        pagina.filtrarPorPeriodo(dia, dia);
        conferirListaESaldo(List.of("Despesa do período"), "R$ 80,00");

        pagina.limparFiltros();
        conferirListaESaldo(listaCompleta, "R$ 65,00");
    }

    private void conferirListaESaldo(List<String> descricoesEsperadas, String saldoEsperado) {
        By descricoes = By.cssSelector("[data-testid='linha-lancamento'] td:nth-child(2)");
        By saldo = By.cssSelector("[data-testid='valor-saldo']");

        esperar().ignoring(StaleElementReferenceException.class).until(navegador ->
                navegador.findElements(descricoes).stream()
                        .map(elemento -> elemento.getText())
                        .toList()
                        .equals(descricoesEsperadas)
                        && navegador.findElement(saldo).getText()
                        .replace('\u00a0', ' ')
                        .equals(saldoEsperado)
        );
    }
}