package br.edu.ads.fluxocaixa.e2e.paginas;

import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedCondition;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * Page Object da tela única da aplicação. Concentra todos os localizadores (data-testid, rótulos e
 * aria-label; nenhum XPath absoluto) para que os testes só descrevam o fluxo do usuário.
 */
public class PaginaPrincipal {

    private static final By FORM_NOVO = By.cssSelector("form[aria-label='Novo lançamento']");
    private static final By FORM_EDICAO = By.cssSelector("form[aria-label='Editar lançamento']");
    private static final By DIALOGO_EDICAO = By.xpath(
            "//div[@role='dialog'][.//h2[normalize-space()='Editar lançamento']]");
    private static final By FORM_FILTROS = By.cssSelector("form[aria-label='Filtros']");
    private static final By LINHAS = By.cssSelector("[data-testid='linha-lancamento']");
    private static final By SALDO = By.cssSelector("[data-testid='valor-saldo']");
    private static final By ENTRADAS = By.cssSelector("[data-testid='valor-entradas']");
    private static final By SAIDAS = By.cssSelector("[data-testid='valor-saidas']");
    private static final By PAGINACAO = By.cssSelector("[data-testid='paginacao-info']");
    private static final By SUCESSO = By.cssSelector("[data-testid='mensagem-sucesso']");
    private static final By ERRO_ACAO = By.cssSelector("[data-testid='mensagem-erro-acao']");
    private static final By ERRO_FORMULARIO = By.cssSelector("[data-testid='erro-formulario']");
    private static final By CARREGANDO = By.cssSelector("[role='status']");

    private final WebDriver driver;
    private final WebDriverWait espera;

    public PaginaPrincipal(WebDriver driver, WebDriverWait espera) {
        this.driver = driver;
        this.espera = espera;
    }

    // ------------------------------------------------------------------ carregamento

    /** Espera o formulário existir (a aplicação montou) e o "Carregando…" sumir. */
    public PaginaPrincipal aguardarCarregar() {
        espera.until(ExpectedConditions.presenceOfElementLocated(FORM_NOVO));
        espera.until(ExpectedConditions.invisibilityOfElementLocated(CARREGANDO));
        return this;
    }

    // ------------------------------------------------------------------ formulário de cadastro

    /** Preenche o formulário "Novo lançamento" sem enviar (permite testar dados inválidos). */
    public void preencherNovo(String descricao, String valor, String tipo, String categoria, String dataIso) {
        WebElement form = driver.findElement(FORM_NOVO);
        preencherFormulario(form, descricao, valor, tipo, categoria, dataIso);
    }

    public void enviarNovo() {
        driver.findElement(FORM_NOVO)
                .findElement(By.xpath(".//button[normalize-space()='Registrar lançamento']")).click();
    }

    /** Atalho: preenche e envia o formulário de cadastro. */
    public void registrar(String descricao, String valor, String tipo, String categoria, String dataIso) {
        preencherNovo(descricao, valor, tipo, categoria, dataIso);
        enviarNovo();
    }

    public String erroDoCampo(String campo) {
        By localizador = By.cssSelector("[data-testid='erro-" + campo + "']");
        return espera.until(ExpectedConditions.visibilityOfElementLocated(localizador)).getText();
    }

    public String erroDoFormulario() {
        return espera.until(ExpectedConditions.visibilityOfElementLocated(ERRO_FORMULARIO)).getText();
    }

    public String mensagemDeSucesso() {
        return espera.until(ExpectedConditions.visibilityOfElementLocated(SUCESSO)).getText();
    }

    public String mensagemDeErroDaAcao() {
        return espera.until(ExpectedConditions.visibilityOfElementLocated(ERRO_ACAO)).getText();
    }

    // ------------------------------------------------------------------ tabela

    public void esperarQuantidadeDeLinhas(int quantidade) {
        espera.until(ExpectedConditions.numberOfElementsToBe(LINHAS, quantidade));
    }

    public int quantidadeDeLinhas() {
        return driver.findElements(LINHAS).size();
    }

    public void esperarLinhaComDescricao(String descricao) {
        espera.until(ExpectedConditions.presenceOfElementLocated(botaoPorRotulo("Editar " + descricao)));
    }

    public boolean temLinhaComDescricao(String descricao) {
        return !driver.findElements(botaoPorRotulo("Editar " + descricao)).isEmpty();
    }

    public WebElement botaoEditar(String descricao) {
        return driver.findElement(botaoPorRotulo("Editar " + descricao));
    }

    public WebElement botaoExcluir(String descricao) {
        return driver.findElement(botaoPorRotulo("Excluir " + descricao));
    }

    public DialogoConfirmacao clicarExcluir(String descricao) {
        botaoExcluir(descricao).click();
        return new DialogoConfirmacao(driver, espera).aguardarAbrir();
    }

    // ------------------------------------------------------------------ resumo

    public void esperarSaldo(String textoEsperado) {
        esperarTexto(SALDO, textoEsperado);
    }

    public void esperarEntradas(String textoEsperado) {
        esperarTexto(ENTRADAS, textoEsperado);
    }

    public void esperarSaidas(String textoEsperado) {
        esperarTexto(SAIDAS, textoEsperado);
    }

    // ------------------------------------------------------------------ filtros

    public void filtrarPorTipo(String rotuloDoTipo) {
        WebElement filtros = driver.findElement(FORM_FILTROS);
        new Select(campo(filtros, "Filtrar por tipo")).selectByVisibleText(rotuloDoTipo);
    }

    public void filtrarPorPeriodo(String dataInicioIso, String dataFimIso) {
        WebElement filtros = driver.findElement(FORM_FILTROS);
        preencherData(campo(filtros, "Data inicial"), dataInicioIso);
        preencherData(campo(filtros, "Data final"), dataFimIso);
    }

    public void limparFiltros() {
        driver.findElement(FORM_FILTROS)
                .findElement(By.xpath(".//button[normalize-space()='Limpar filtros']")).click();
    }

    // ------------------------------------------------------------------ paginação

    public void clicarProxima() {
        driver.findElement(By.xpath("//nav[@aria-label='Paginação']//button[normalize-space()='Próxima']")).click();
    }

    public void esperarPaginacao(String textoEsperado) {
        esperarTexto(PAGINACAO, textoEsperado);
    }

    // ------------------------------------------------------------------ edição

    public void abrirEdicao(String descricao) {
        botaoEditar(descricao).click();
        espera.until(ExpectedConditions.visibilityOfElementLocated(DIALOGO_EDICAO));
    }

    /** Troca descrição e valor no diálogo de edição (os campos já vêm preenchidos). */
    public void alterarNaEdicao(String novaDescricao, String novoValor) {
        WebElement form = driver.findElement(FORM_EDICAO);
        substituirTexto(campo(form, "Descrição"), novaDescricao);
        substituirTexto(campo(form, "Valor (R$)"), novoValor);
    }

    public void salvarEdicao() {
        driver.findElement(FORM_EDICAO)
                .findElement(By.xpath(".//button[normalize-space()='Salvar alterações']")).click();
    }

    public void aguardarFecharEdicao() {
        espera.until(ExpectedConditions.invisibilityOfElementLocated(DIALOGO_EDICAO));
    }

    // ------------------------------------------------------------------ apoio

    private static By botaoPorRotulo(String rotulo) {
        return By.cssSelector("button[aria-label='" + rotulo + "']");
    }

    private void preencherFormulario(WebElement form, String descricao, String valor, String tipo,
                                     String categoria, String dataIso) {
        campo(form, "Descrição").sendKeys(descricao);
        campo(form, "Valor (R$)").sendKeys(valor);
        new Select(campo(form, "Tipo")).selectByVisibleText(tipo);           // "Entrada" ou "Saída"
        new Select(campo(form, "Categoria")).selectByVisibleText(categoria); // ex.: "Salário"
        preencherData(campo(form, "Data"), dataIso);
    }

    /** Encontra o campo pelo texto do label (o id é gerado pelo React, então vamos pelo atributo "for"). */
    private WebElement campo(WebElement form, String rotulo) {
        WebElement label = form.findElement(By.xpath(".//label[normalize-space()='" + rotulo + "']"));
        return form.findElement(By.id(label.getDomAttribute("for")));
    }

    /** Apaga o conteúdo digitando Backspace (clear() não avisa o React) e digita o novo texto. */
    private static void substituirTexto(WebElement campo, String novoTexto) {
        String atual = campo.getDomProperty("value");
        campo.sendKeys(Keys.END);
        for (int i = 0; i < atual.length(); i++) {
            campo.sendKeys(Keys.BACK_SPACE);
        }
        campo.sendKeys(novoTexto);
    }

    /** Preenche um input type="date" avisando o React (sendKeys depende do idioma do navegador). */
    private void preencherData(WebElement campo, String dataIso) {
        ((JavascriptExecutor) driver).executeScript(
                "const el = arguments[0];"
                        + "Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set.call(el, arguments[1]);"
                        + "el.dispatchEvent(new Event('input', { bubbles: true }));",
                campo, dataIso);
    }

    /**
     * Espera o texto do elemento ficar igual ao esperado. O formatador de moeda usa espaço não
     * separável entre "R$" e o número; normalizamos para não depender de como o driver o devolve.
     */
    private void esperarTexto(By localizador, String textoEsperado) {
        String esperado = normalizar(textoEsperado);
        espera.until((ExpectedCondition<Boolean>) d -> {
            try {
                return normalizar(d.findElement(localizador).getText()).equals(esperado);
            } catch (StaleElementReferenceException | NoSuchElementException e) {
                return false; // a tela está se redesenhando; tenta de novo
            }
        });
    }

    private static String normalizar(String texto) {
        return texto.replace(' ', ' ').trim();
    }

    /** Textos das linhas atuais da tabela (útil para depurar falhas). */
    public List<String> textosDasLinhas() {
        return driver.findElements(LINHAS).stream().map(WebElement::getText).toList();
    }
}
