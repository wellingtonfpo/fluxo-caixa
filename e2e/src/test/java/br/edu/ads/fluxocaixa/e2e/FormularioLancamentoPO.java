package br.edu.ads.fluxocaixa.e2e;

import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * Page Object de um formulário de lançamento (o de cadastro na página ou o de edição no diálogo).
 * Os campos são localizados pelo rótulo (label), como um usuário os encontraria.
 */
public class FormularioLancamentoPO {

    private final WebDriver driver;
    private final By raiz;

    FormularioLancamentoPO(WebDriver driver, String rotuloAcessivel) {
        this.driver = driver;
        this.raiz = By.cssSelector("form[aria-label='" + rotuloAcessivel + "']");
    }

    private WebElement form() {
        return driver.findElement(raiz);
    }

    private WebElement campo(String rotulo) {
        String id = form().findElement(By.xpath(".//label[normalize-space()='" + rotulo + "']")).getDomAttribute("for");
        return driver.findElement(By.id(id));
    }

    public FormularioLancamentoPO descricao(String texto) {
        digitar(campo("Descrição"), texto);
        return this;
    }

    public FormularioLancamentoPO valor(String texto) {
        digitar(campo("Valor (R$)"), texto);
        return this;
    }

    public FormularioLancamentoPO tipo(String rotulo) {
        new Select(campo("Tipo")).selectByVisibleText(rotulo);
        return this;
    }

    public FormularioLancamentoPO categoria(String rotulo) {
        new Select(campo("Categoria")).selectByVisibleText(rotulo);
        return this;
    }

    public FormularioLancamentoPO data(String dataIso) {
        BaseE2ETest.preencherData(campo("Data"), dataIso);
        return this;
    }

    public void enviar(String rotuloBotao) {
        form().findElement(By.xpath(".//button[normalize-space()='" + rotuloBotao + "']")).click();
    }

    public String valorDoCampo(String rotulo) {
        return campo(rotulo).getDomProperty("value");
    }

    /** Mensagem de erro exibida junto a um campo (descricao, valor, tipo, categoria, data). */
    public String erroDoCampo(String campo) {
        return esperar().until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector("form[aria-label] [data-testid='erro-" + campo + "']"))).getText();
    }

    /** Espera o erro de um campo mudar para o texto esperado (útil ao reenviar o formulário). */
    public FormularioLancamentoPO aguardarErroDoCampo(String campo, String esperado) {
        esperar().until(ExpectedConditions.textToBe(
                By.cssSelector("form[aria-label] [data-testid='erro-" + campo + "']"), esperado));
        return this;
    }

    /** Erro devolvido pela API (role=alert dentro do formulário). */
    public String erroGeral() {
        return esperar().until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector("[data-testid='erro-formulario']"))).getText();
    }

    /** Apaga o conteúdo com Backspace, para o React perceber a mudança (clear() não dispara onChange). */
    private void digitar(WebElement campo, String texto) {
        String atual = campo.getDomProperty("value");
        campo.click();
        campo.sendKeys(Keys.END);
        for (int i = 0; atual != null && i < atual.length(); i++) {
            campo.sendKeys(Keys.BACK_SPACE);
        }
        campo.sendKeys(texto);
    }

    private WebDriverWait esperar() {
        return new WebDriverWait(driver, BaseE2ETest.TEMPO_MAXIMO);
    }
}
