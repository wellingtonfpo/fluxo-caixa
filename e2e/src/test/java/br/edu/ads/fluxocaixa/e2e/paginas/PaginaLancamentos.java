package br.edu.ads.fluxocaixa.e2e.paginas;

import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * Page Object da página principal. Concentra todos os localizadores: os testes falam em
 * "registrar", "filtrar", "saldo", nunca em seletores CSS.
 */
public class PaginaLancamentos {

    private static final By STATUS_CARREGANDO = By.cssSelector("[role='status']");
    private static final By LINHAS = By.cssSelector("[data-testid='linha-lancamento']");
    private static final By VALOR_ENTRADAS = By.cssSelector("[data-testid='valor-entradas']");
    private static final By VALOR_SAIDAS = By.cssSelector("[data-testid='valor-saidas']");
    private static final By VALOR_SALDO = By.cssSelector("[data-testid='valor-saldo']");
    private static final By MENSAGEM_SUCESSO = By.cssSelector("[data-testid='mensagem-sucesso']");
    private static final By MENSAGEM_ERRO_ACAO = By.cssSelector("[data-testid='mensagem-erro-acao']");
    private static final By ERRO_FORMULARIO = By.cssSelector("[data-testid='erro-formulario']");
    private static final By INFO_PAGINACAO = By.cssSelector("[data-testid='paginacao-info']");
    private static final By FORM_NOVO = By.cssSelector("form[aria-label='Novo lançamento']");
    private static final By FORM_FILTROS = By.cssSelector("form[aria-label='Filtros']");
    private static final By NAV_PAGINACAO = By.cssSelector("nav[aria-label='Paginação']");

    private final WebDriver driver;
    private final WebDriverWait espera;
    private final String url;

    public PaginaLancamentos(WebDriver driver, WebDriverWait espera, String url) {
        this.driver = driver;
        this.espera = espera;
        this.url = url;
    }

    // ------------------------------------------------------------ navegação e esperas

    /** Abre (ou reabre) a página e espera o primeiro carregamento terminar. */
    public PaginaLancamentos abrir() {
        driver.get(url);
        return esperarCarregamento();
    }

    public PaginaLancamentos esperarCarregamento() {
        espera.until(ExpectedConditions.invisibilityOfElementLocated(STATUS_CARREGANDO));
        espera.until(ExpectedConditions.not(ExpectedConditions.textToBe(VALOR_SALDO, "—")));
        return this;
    }

    /** Espera a tabela ter exatamente esta quantidade de linhas. */
    public PaginaLancamentos esperarLinhas(int quantidade) {
        espera.until(ExpectedConditions.numberOfElementsToBe(LINHAS, quantidade));
        return this;
    }

    /** Espera o saldo mostrar o valor informado (comparação com espaço comum no lugar do U+00A0). */
    public PaginaLancamentos esperarSaldo(String esperado) {
        espera.until(d -> normalizar(d.findElement(VALOR_SALDO).getText()).equals(esperado));
        return this;
    }

    public PaginaLancamentos esperarDescricoes(List<String> esperadas) {
        // refreshed: se o React trocar as linhas durante a leitura (elemento obsoleto), tenta de novo.
        espera.until(ExpectedConditions.refreshed(d -> descricoes().equals(esperadas)));
        return this;
    }

    // ------------------------------------------------------------ leitura

    public List<String> descricoes() {
        return driver.findElements(LINHAS).stream()
                .map(linha -> linha.findElements(By.tagName("td")).get(1).getText())
                .toList();
    }

    public int quantidadeDeLinhas() {
        return driver.findElements(LINHAS).size();
    }

    /** Valor exibido na coluna Valor da linha com a descrição dada (ex.: "-R$ 100,00"). */
    public String valorDaLinha(String descricao) {
        return normalizar(linha(descricao).findElements(By.tagName("td")).get(4).getText());
    }

    public String totalEntradas() {
        return normalizar(driver.findElement(VALOR_ENTRADAS).getText());
    }

    public String totalSaidas() {
        return normalizar(driver.findElement(VALOR_SAIDAS).getText());
    }

    public String saldo() {
        return normalizar(driver.findElement(VALOR_SALDO).getText());
    }

    public boolean listaVazia() {
        return !driver.findElements(By.xpath("//p[normalize-space()='Nenhum lançamento encontrado.']")).isEmpty();
    }

    public String mensagemSucesso() {
        return espera.until(ExpectedConditions.visibilityOfElementLocated(MENSAGEM_SUCESSO)).getText();
    }

    public String erroDoFormulario() {
        return espera.until(ExpectedConditions.visibilityOfElementLocated(ERRO_FORMULARIO)).getText();
    }

    public String erroDeAcao() {
        return espera.until(ExpectedConditions.visibilityOfElementLocated(MENSAGEM_ERRO_ACAO)).getText();
    }

    /** Mensagem de erro exibida junto a um campo (descricao, valor, tipo, categoria ou data). */
    public String erroDoCampo(String campo) {
        By erro = By.cssSelector("[data-testid='erro-" + campo + "']");
        return espera.until(ExpectedConditions.visibilityOfElementLocated(erro)).getText();
    }

    /** Espera a mensagem de um campo mudar para o texto esperado (útil ao reenviar o formulário). */
    public PaginaLancamentos esperarErroDoCampo(String campo, String esperado) {
        espera.until(ExpectedConditions.textToBe(By.cssSelector("[data-testid='erro-" + campo + "']"), esperado));
        return this;
    }

    public boolean campoTemErro(String campo) {
        return !driver.findElements(By.cssSelector("[data-testid='erro-" + campo + "']")).isEmpty();
    }

    public String infoPaginacao() {
        return driver.findElement(INFO_PAGINACAO).getText();
    }

    public WebElement botaoEditar(String descricao) {
        return driver.findElement(By.cssSelector("button[aria-label='Editar " + descricao + "']"));
    }

    public WebElement botaoExcluir(String descricao) {
        return driver.findElement(By.cssSelector("button[aria-label='Excluir " + descricao + "']"));
    }

    // ------------------------------------------------------------ ações

    /** Preenche e envia o formulário de novo lançamento. Tipo e categoria são os textos das opções. */
    public PaginaLancamentos registrar(String descricao, String valor, String tipo, String categoria, String dataIso) {
        WebElement form = driver.findElement(FORM_NOVO);
        FormularioLancamento.preencher(driver, form, descricao, valor, tipo, categoria, dataIso);
        form.findElement(By.xpath(".//button[normalize-space()='Registrar lançamento']")).click();
        return this;
    }

    public PaginaLancamentos enviarFormularioVazio() {
        driver.findElement(FORM_NOVO).findElement(By.xpath(".//button[normalize-space()='Registrar lançamento']")).click();
        return this;
    }

    public DialogoEdicao editar(String descricao) {
        botaoEditar(descricao).click();
        return new DialogoEdicao(driver, espera);
    }

    public DialogoConfirmacao excluir(String descricao) {
        botaoExcluir(descricao).click();
        return new DialogoConfirmacao(driver, espera);
    }

    public PaginaLancamentos filtrarPorTipo(String tipo) {
        new Select(campoFiltro("Filtrar por tipo")).selectByVisibleText(tipo);
        return this;
    }

    public PaginaLancamentos filtrarPorPeriodo(String inicioIso, String fimIso) {
        preencherData(campoFiltro("Data inicial"), inicioIso);
        preencherData(campoFiltro("Data final"), fimIso);
        return this;
    }

    public PaginaLancamentos limparFiltros() {
        driver.findElement(FORM_FILTROS).findElement(By.xpath(".//button[normalize-space()='Limpar filtros']")).click();
        return this;
    }

    public PaginaLancamentos proximaPagina() {
        driver.findElement(NAV_PAGINACAO).findElement(By.xpath(".//button[normalize-space()='Próxima']")).click();
        return this;
    }

    public PaginaLancamentos paginaAnterior() {
        driver.findElement(NAV_PAGINACAO).findElement(By.xpath(".//button[normalize-space()='Anterior']")).click();
        return this;
    }

    public WebElement botaoProxima() {
        return driver.findElement(NAV_PAGINACAO).findElement(By.xpath(".//button[normalize-space()='Próxima']"));
    }

    // ------------------------------------------------------------ apoio

    private WebElement linha(String descricao) {
        return driver.findElements(LINHAS).stream()
                .filter(l -> l.findElements(By.tagName("td")).get(1).getText().equals(descricao))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Linha não encontrada: " + descricao));
    }

    private WebElement campoFiltro(String rotulo) {
        return FormularioLancamento.campoPorRotulo(driver.findElement(FORM_FILTROS), rotulo);
    }

    /** O Selenium pode devolver o U+00A0 de "R$ 1,00"; os testes comparam com espaço comum. */
    static String normalizar(String texto) {
        return texto.replace(' ', ' ').trim();
    }

    /** Mesmo truque da BaseE2ETest: define o valor do input date e dispara o evento que o React escuta. */
    static void preencherData(WebDriver driver, WebElement campo, String dataIso) {
        ((JavascriptExecutor) driver).executeScript(
                "const el = arguments[0];"
                        + "Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set.call(el, arguments[1]);"
                        + "el.dispatchEvent(new Event('input', { bubbles: true }));",
                campo, dataIso);
    }

    private void preencherData(WebElement campo, String dataIso) {
        preencherData(driver, campo, dataIso);
    }

    /** Substitui o texto de um input controlado pelo React (clear() não dispara onChange). */
    static void substituirTexto(WebElement campo, String texto) {
        campo.sendKeys(Keys.chord(Keys.CONTROL, "a"));
        campo.sendKeys(Keys.BACK_SPACE);
        campo.sendKeys(texto);
    }
}
