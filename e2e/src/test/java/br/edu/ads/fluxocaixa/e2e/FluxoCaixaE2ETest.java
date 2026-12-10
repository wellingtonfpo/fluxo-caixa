package br.edu.ads.fluxocaixa.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.support.ui.ExpectedConditions;

import br.edu.ads.fluxocaixa.e2e.pages.DialogoConfirmacaoPage;
import br.edu.ads.fluxocaixa.e2e.pages.DialogoEdicaoPage;
import br.edu.ads.fluxocaixa.e2e.pages.PaginaLancamentosPage;

class FluxoCaixaE2ETest extends BaseE2ETest {

    private PaginaLancamentosPage pagina() {
        return new PaginaLancamentosPage(driver);
    }

    @Test
    void deveRegistrarEntradaAtualizandoListaEResumo() {
        PaginaLancamentosPage pagina = pagina();
        pagina.registrar("Salário E2E", "500.00", "ENTRADA", "SALARIO",
                ApiE2E.hoje().toString());

        esperar().until(ExpectedConditions.visibilityOfElementLocated(
                By.xpath("//tr[@data-testid='linha-lancamento'][.//td[normalize-space()='Salário E2E']]")));
        assertThat(pagina.textoEntradas().replace("\u00A0", " ")).contains("500");
        assertThat(pagina.textoSaldo().replace("\u00A0", " ")).contains("500");
        assertThat(pagina.mensagemSucesso()).isEqualTo("Lançamento registrado com sucesso.");
    }

    @Test
    void deveRegistrarSaidaReducandoSaldo() {
        ApiE2E.criarLancamento("Saldo inicial", "200.00", "ENTRADA", "SALARIO", ApiE2E.hoje());
        driver.navigate().refresh();

        PaginaLancamentosPage pagina = pagina();
        pagina.registrar("Mercado E2E", "50.00", "SAIDA", "ALIMENTACAO",
                ApiE2E.hoje().toString());

        esperar().until(ExpectedConditions.textToBePresentInElementLocated(
                By.cssSelector("[data-testid='valor-saldo']"), "150"));
        assertThat(pagina.textoSaidas().replace("\u00A0", " ")).contains("50");
        assertThat(pagina.linhas()).hasSize(2);
    }

    @Test
    void deveRecusarSaidaMaiorQueSaldo() {
        ApiE2E.criarLancamento("Saldo inicial", "100.00", "ENTRADA", "SALARIO", ApiE2E.hoje());
        driver.navigate().refresh();

        PaginaLancamentosPage pagina = pagina();
        pagina.registrar("Saída excessiva", "101.00", "SAIDA", "ALIMENTACAO",
                ApiE2E.hoje().toString());

        String erro = esperar().until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector("[data-testid='erro-formulario']"))).getText();
        assertThat(erro).isNotBlank();
        assertThat(pagina.linhas()).hasSize(1);
    }

    @Test
    void deveValidarFormularioSemCriarRegistro() {
        PaginaLancamentosPage pagina = pagina();
        pagina.registrar("", "0", "", "", ApiE2E.hoje().toString());

        esperar().until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector("[data-testid='erro-descricao']")));
        assertThat(driver.findElements(By.cssSelector("[data-testid='erro-descricao']")).size()).isEqualTo(1);
        assertThat(driver.findElements(By.cssSelector("[data-testid='erro-valor']")).size()).isEqualTo(1);
        assertThat(driver.findElements(By.cssSelector("[data-testid='erro-tipo']")).size()).isEqualTo(1);
        assertThat(driver.findElements(By.cssSelector("[data-testid='erro-categoria']")).size()).isEqualTo(1);
        assertThat(pagina.linhas()).isEmpty();
    }

    @Test
    void deveFiltrarPorTipoEPorPeriodoELimparFiltros() {
        LocalDate hoje = ApiE2E.hoje();
        ApiE2E.criarLancamento("Entrada janeiro", "100.00", "ENTRADA", "SALARIO",
                LocalDate.of(hoje.getYear(), 1, 10));
        ApiE2E.criarLancamento("Saída janeiro", "20.00", "SAIDA", "ALIMENTACAO",
                LocalDate.of(hoje.getYear(), 1, 20));
        driver.navigate().refresh();

        PaginaLancamentosPage pagina = pagina();
        pagina.filtrarPorTipoCorreto("ENTRADA");
        esperar().until(ExpectedConditions.textToBePresentInElementLocated(
                By.xpath("//table"), "Entrada janeiro"));
        assertThat(pagina.linhas()).hasSize(1);

        pagina.filtrarPorPeriodo(hoje.withMonth(1).withDayOfMonth(1).toString(),
                hoje.withMonth(1).withDayOfMonth(31).toString());
        esperar().until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector("[data-testid='linha-lancamento']")));
        pagina.limparFiltros();
        esperar().until(ExpectedConditions.numberOfElementsToBe(
                By.cssSelector("[data-testid='linha-lancamento']"), 2));
        assertThat(pagina.linhas()).hasSize(2);
    }

    @Test
    void deveEditarLancamentoViaModal() {
        ApiE2E.criarLancamento("Para editar", "100.00", "ENTRADA", "SALARIO", ApiE2E.hoje());
        driver.navigate().refresh();

        PaginaLancamentosPage pagina = pagina();
        pagina.editar("Para editar");
        new DialogoEdicaoPage(driver).alterar("Editado E2E", "120.00", "ENTRADA",
                "VENDAS", ApiE2E.hoje().toString());

        esperar().until(ExpectedConditions.visibilityOfElementLocated(
                By.xpath("//tr[@data-testid='linha-lancamento'][.//td[normalize-space()='Editado E2E']]")));
        assertThat(pagina.textoEntradas().replace("\u00A0", " ")).contains("120");
        assertThat(pagina.mensagemSucesso()).isEqualTo("Lançamento atualizado com sucesso.");
    }

    @Test
    void deveExcluirComConfirmacaoECancelarEmCenarioDistinto() {
        ApiE2E.criarLancamento("Excluir confirmado", "100.00", "ENTRADA", "SALARIO", ApiE2E.hoje());
        ApiE2E.criarLancamento("Excluir cancelado", "50.00", "ENTRADA", "VENDAS", ApiE2E.hoje());
        driver.navigate().refresh();

        PaginaLancamentosPage pagina = pagina();
        pagina.excluir("Excluir confirmado");
        new DialogoConfirmacaoPage(driver).confirmar();
        esperar().until(ExpectedConditions.invisibilityOfElementLocated(
                By.xpath("//tr[@data-testid='linha-lancamento'][.//td[normalize-space()='Excluir confirmado']]")));

        pagina.excluir("Excluir cancelado");
        new DialogoConfirmacaoPage(driver).cancelar();
        esperar().until(ExpectedConditions.invisibilityOfElementLocated(By.cssSelector("div[role='dialog']")));
        assertThat(pagina.linhaComDescricao("Excluir cancelado")).isNotNull();
    }

    @Test
    void deveDesabilitarAcoesCom31Dias() {
        ApiE2E.criarLancamento("Lançamento antigo", "100.00", "ENTRADA", "SALARIO",
                ApiE2E.hoje().minusDays(31));
        driver.navigate().refresh();

        PaginaLancamentosPage pagina = pagina();
        org.openqa.selenium.WebElement linha = pagina.linhaComDescricao("Lançamento antigo");
        assertThat(linha.findElement(By.xpath(".//button[@aria-label='Editar Lançamento antigo']")).isEnabled())
                .isFalse();
        assertThat(linha.findElement(By.xpath(".//button[@aria-label='Excluir Lançamento antigo']")).isEnabled())
                .isFalse();
    }

    @Test
    void deveNavegarEntrePaginas() {
        LocalDate hoje = ApiE2E.hoje();
        for (int i = 1; i <= 11; i++) {
            ApiE2E.criarLancamento("Item " + i, "10.00", "ENTRADA", "OUTROS", hoje);
        }
        driver.navigate().refresh();

        PaginaLancamentosPage pagina = pagina();
        esperar().until(ExpectedConditions.textToBe(By.cssSelector("[data-testid='paginacao-info']"),
                "Página 1 de 2"));
        assertThat(pagina.paginacao()).isEqualTo("Página 1 de 2");

        pagina.paginaProxima();
        esperar().until(ExpectedConditions.textToBe(By.cssSelector("[data-testid='paginacao-info']"),
                "Página 2 de 2"));
        assertThat(pagina.paginacao()).isEqualTo("Página 2 de 2");

        pagina.paginaAnterior();
        esperar().until(ExpectedConditions.textToBe(By.cssSelector("[data-testid='paginacao-info']"),
                "Página 1 de 2"));
    }
}
