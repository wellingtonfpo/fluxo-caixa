package br.edu.ads.fluxocaixa.e2e.paginas;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/** Page Object do diálogo "Confirmar exclusão" (div com role="dialog"). */
public class DialogoConfirmacao {

    private static final By DIALOGO = By.xpath(
            "//div[@role='dialog'][.//h2[normalize-space()='Confirmar exclusão']]");
    private static final By CONFIRMAR = By.xpath(".//button[normalize-space()='Confirmar']");
    private static final By CANCELAR = By.xpath(".//button[normalize-space()='Cancelar']");

    private final WebDriver driver;
    private final WebDriverWait espera;

    public DialogoConfirmacao(WebDriver driver, WebDriverWait espera) {
        this.driver = driver;
        this.espera = espera;
    }

    public DialogoConfirmacao aguardarAbrir() {
        espera.until(ExpectedConditions.visibilityOfElementLocated(DIALOGO));
        return this;
    }

    public String mensagem() {
        return driver.findElement(DIALOGO).findElement(By.tagName("p")).getText();
    }

    public void confirmar() {
        espera.until(ExpectedConditions.visibilityOfElementLocated(DIALOGO))
                .findElement(CONFIRMAR).click();
    }

    public void cancelar() {
        espera.until(ExpectedConditions.visibilityOfElementLocated(DIALOGO))
                .findElement(CANCELAR).click();
    }

    public void aguardarFechar() {
        espera.until(ExpectedConditions.invisibilityOfElementLocated(DIALOGO));
    }
}
