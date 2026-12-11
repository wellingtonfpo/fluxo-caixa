package br.edu.ads.fluxocaixa.e2e;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/** Page Object do diálogo de confirmação de exclusão (role=dialog com Confirmar e Cancelar). */
public class DialogoConfirmacaoPO {

    private static final By DIALOGO = By.cssSelector("div[role='dialog']");

    private final WebDriver driver;
    private final WebElement dialogo;

    DialogoConfirmacaoPO(WebDriver driver) {
        this.driver = driver;
        this.dialogo = esperar().until(ExpectedConditions.visibilityOfElementLocated(DIALOGO));
    }

    public String mensagem() {
        return dialogo.findElement(By.tagName("p")).getText();
    }

    public void confirmar() {
        dialogo.findElement(By.xpath(".//button[normalize-space()='Confirmar']")).click();
        aguardarFechar();
    }

    public void cancelar() {
        dialogo.findElement(By.xpath(".//button[normalize-space()='Cancelar']")).click();
        aguardarFechar();
    }

    private void aguardarFechar() {
        esperar().until(ExpectedConditions.invisibilityOfElementLocated(DIALOGO));
    }

    private WebDriverWait esperar() {
        return new WebDriverWait(driver, BaseE2ETest.TEMPO_MAXIMO);
    }
}
