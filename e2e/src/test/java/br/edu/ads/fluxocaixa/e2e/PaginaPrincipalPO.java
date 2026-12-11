package br.edu.ads.fluxocaixa.e2e;

import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;

/** Page Object da página principal: cartões de resumo, tabela, filtros, paginação e mensagens. */
public class PaginaPrincipalPO {

    private static final By LINHAS = By.cssSelector("[data-testid='linha-lancamento']");
    private static final By CARREGANDO = By.cssSelector("[role='status']");
    private static final By FILTROS = By.cssSelector("form[aria-label='Filtros']");

    private final WebDriver driver;

    public PaginaPrincipalPO(WebDriver driver) {
        this.driver = driver;
    }

    /** Recarrega a página e espera a lista terminar de carregar. */
    public PaginaPrincipalPO abrir() {
        driver.navigate().refresh();
        return aguardarCarregamento();
    }

    public PaginaPrincipalPO aguardarCarregamento() {
        esperar().until(ExpectedConditions.invisibilityOfElementLocated(CARREGANDO));
        return this;
    }

    // ------------------------------------------------------------ formulários e diálogos

    public FormularioLancamentoPO formularioNovo() {
        return new FormularioLancamentoPO(driver, "Novo lançamento");
    }

    public FormularioLancamentoPO editar(String descricao) {
        botaoDaLinha("Editar", descricao).click();
        esperar().until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector("form[aria-label='Editar lançamento']")));
        return new FormularioLancamentoPO(driver, "Editar lançamento");
    }

    public DialogoConfirmacaoPO excluir(String descricao) {
        botaoDaLinha("Excluir", descricao).click();
        return new DialogoConfirmacaoPO(driver);
    }

    public WebElement botaoDaLinha(String acao, String descricao) {
        return driver.findElement(By.cssSelector("button[aria-label='" + acao + " " + descricao + "']"));
    }

    // ------------------------------------------------------------ tabela

    public List<WebElement> linhas() {
        return driver.findElements(LINHAS);
    }

    public PaginaPrincipalPO aguardarQuantidadeDeLinhas(int quantidade) {
        if (quantidade == 0) {
            esperar().until(ExpectedConditions.textToBePresentInElementLocated(By.tagName("main"),
                    "Nenhum lançamento encontrado."));
        } else {
            esperar().until(ExpectedConditions.numberOfElementsToBe(LINHAS, quantidade));
        }
        return this;
    }

    /** Texto da linha que contém a descrição (data, descrição, categoria, tipo, valor). */
    public String textoDaLinha(String descricao) {
        return normalizar(esperar().until(ExpectedConditions.visibilityOfElementLocated(
                By.xpath("//tr[@data-testid='linha-lancamento'][td[normalize-space()='" + descricao + "']]"))).getText());
    }

    // ------------------------------------------------------------ resumo

    public String saldo() {
        return texto("valor-saldo");
    }

    public String entradas() {
        return texto("valor-entradas");
    }

    public String saidas() {
        return texto("valor-saidas");
    }

    /** Espera um cartão de resumo mostrar o valor esperado (ex.: "R$ 1.234,56"). */
    public PaginaPrincipalPO aguardarCartao(String testId, String esperado) {
        esperar().until(d -> texto(testId).equals(esperado));
        return this;
    }

    // ------------------------------------------------------------ filtros e paginação

    public PaginaPrincipalPO filtrarPorTipo(String rotulo) {
        new Select(campoDoFiltro("Filtrar por tipo")).selectByVisibleText(rotulo);
        return this;
    }

    public PaginaPrincipalPO filtrarPorPeriodo(String inicioIso, String fimIso) {
        BaseE2ETest.preencherData(campoDoFiltro("Data inicial"), inicioIso);
        BaseE2ETest.preencherData(campoDoFiltro("Data final"), fimIso);
        return this;
    }

    public PaginaPrincipalPO limparFiltros() {
        driver.findElement(FILTROS).findElement(By.xpath(".//button[normalize-space()='Limpar filtros']")).click();
        return this;
    }

    public String valorDoFiltro(String rotulo) {
        return campoDoFiltro(rotulo).getDomProperty("value");
    }

    public PaginaPrincipalPO proximaPagina() {
        botaoPaginacao("Próxima").click();
        return this;
    }

    public PaginaPrincipalPO paginaAnterior() {
        botaoPaginacao("Anterior").click();
        return this;
    }

    public WebElement botaoPaginacao(String rotulo) {
        return driver.findElement(By.cssSelector("nav[aria-label='Paginação']"))
                .findElement(By.xpath(".//button[normalize-space()='" + rotulo + "']"));
    }

    public PaginaPrincipalPO aguardarInfoPaginacao(String esperado) {
        esperar().until(ExpectedConditions.textToBe(By.cssSelector("[data-testid='paginacao-info']"), esperado));
        return this;
    }

    // ------------------------------------------------------------ mensagens

    public String mensagemSucesso() {
        return esperar().until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector("[data-testid='mensagem-sucesso']"))).getText();
    }

    // ------------------------------------------------------------ apoio

    private WebElement campoDoFiltro(String rotulo) {
        String id = driver.findElement(FILTROS)
                .findElement(By.xpath(".//label[normalize-space()='" + rotulo + "']")).getDomAttribute("for");
        return driver.findElement(By.id(id));
    }

    private String texto(String testId) {
        return normalizar(driver.findElement(By.cssSelector("[data-testid='" + testId + "']")).getText());
    }

    /** Troca o espaço não separável (U+00A0) de "R$ 1,00" por espaço comum. */
    static String normalizar(String texto) {
        return texto == null ? "" : texto.replace(' ', ' ').trim();
    }

    private WebDriverWait esperar() {
        return new WebDriverWait(driver, BaseE2ETest.TEMPO_MAXIMO);
    }
}
