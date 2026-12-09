package br.edu.ads.fluxocaixa.e2e;

import java.time.LocalDate;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;

class PaginaLancamentos {

    private static final By FORMULARIO =
            By.cssSelector("form[aria-label='Novo lançamento']");
    private static final By FORMULARIO_EDICAO =
            By.cssSelector("[role='dialog'] form[aria-label='Editar lançamento']");
    private static final By FILTROS =
            By.cssSelector("form[aria-label='Filtros']");

    void registrarLancamento(
            String descricao, String valor, String tipo, String categoria, LocalDate data
    ) {
        WebElement formulario = BaseE2ETest.esperar()
                .until(ExpectedConditions.visibilityOfElementLocated(FORMULARIO));

        campo(formulario, "Descrição").sendKeys(descricao);
        campo(formulario, "Valor (R$)").sendKeys(valor);
        new Select(campo(formulario, "Tipo")).selectByValue(tipo);
        new Select(campo(formulario, "Categoria")).selectByValue(categoria);
        BaseE2ETest.preencherData(campo(formulario, "Data"), data.toString());

        formulario.findElement(By.cssSelector("button[type='submit']")).click();
    }

    void filtrarPorTipo(String tipo) {
        new Select(campo(formularioDeFiltros(), "Filtrar por tipo")).selectByValue(tipo);
    }

    void filtrarPorPeriodo(LocalDate inicio, LocalDate fim) {
        WebElement formulario = formularioDeFiltros();
        BaseE2ETest.preencherData(campo(formulario, "Data inicial"), inicio.toString());
        BaseE2ETest.preencherData(campo(formulario, "Data final"), fim.toString());
    }

    void limparFiltros() {
        formularioDeFiltros().findElement(
                By.xpath(".//button[normalize-space()='Limpar filtros']")
        ).click();
    }

    void editarLancamento(String descricao, String novaDescricao, String novoValor) {
        By botaoEditar = By.cssSelector("button[aria-label='Editar " + descricao + "']");
        BaseE2ETest.esperar()
                .until(ExpectedConditions.elementToBeClickable(botaoEditar))
                .click();

        WebElement formulario = BaseE2ETest.esperar()
                .until(ExpectedConditions.visibilityOfElementLocated(FORMULARIO_EDICAO));

        WebElement campoDescricao = campo(formulario, "Descrição");
        campoDescricao.clear();
        campoDescricao.sendKeys(novaDescricao);

        WebElement campoValor = campo(formulario, "Valor (R$)");
        campoValor.clear();
        campoValor.sendKeys(novoValor);

        formulario.findElement(By.cssSelector("button[type='submit']")).click();
    }

    DialogoExclusao abrirExclusao(String descricao) {
        By botaoExcluir = By.cssSelector("button[aria-label='Excluir " + descricao + "']");
        BaseE2ETest.esperar()
                .until(ExpectedConditions.elementToBeClickable(botaoExcluir))
                .click();

        return new DialogoExclusao();
    }

    private WebElement formularioDeFiltros() {
        return BaseE2ETest.esperar()
                .until(ExpectedConditions.visibilityOfElementLocated(FILTROS));
    }

    private WebElement campo(WebElement formulario, String rotulo) {
        String id = formulario.findElement(
                By.xpath(".//label[normalize-space()='" + rotulo + "']")
        ).getDomAttribute("for");

        return formulario.findElement(By.id(id));
    }

    WebElement botaoDaLinha(String acao, String descricao) {
        By localizador = By.cssSelector("button[aria-label='" + acao + " " + descricao + "']");

        return BaseE2ETest.esperar()
                .until(ExpectedConditions.visibilityOfElementLocated(localizador));
    }

    void mudarPagina(String rotulo) {
        BaseE2ETest.esperar()
                .until(ExpectedConditions.elementToBeClickable(botaoPaginacao(rotulo)))
                .click();
    }

    boolean botaoPaginacaoHabilitado(String rotulo) {
        return BaseE2ETest.esperar()
                .until(ExpectedConditions.visibilityOfElementLocated(botaoPaginacao(rotulo)))
                .isEnabled();
    }

    String textoDaPaginacao() {
        return BaseE2ETest.esperar()
                .until(ExpectedConditions.visibilityOfElementLocated(
                        By.cssSelector("[data-testid='paginacao-info']")
                ))
                .getText();
    }

    private By botaoPaginacao(String rotulo) {
        return By.xpath(
                "//nav[@aria-label='Paginação']//button[normalize-space()='" + rotulo + "']"
        );
    }
}