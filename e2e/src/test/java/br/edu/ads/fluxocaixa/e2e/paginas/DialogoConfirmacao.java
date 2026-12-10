package br.edu.ads.fluxocaixa.e2e.paginas;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/** Page Object do diálogo de confirmação de exclusão (role=dialog com Confirmar e Cancelar). */
public class DialogoConfirmacao {

    private static final By DIALOGO = By.cssSelector("div[role='dialog']");

    private final WebDriver driver;
    private final WebDriverWait espera;
    private final WebElement dialogo;

    DialogoConfirmacao(WebDriver driver, WebDriverWait espera) {
        this.driver = driver;
        this.espera = espera;
        this.dialogo = espera.until(ExpectedConditions.visibilityOfElementLocated(DIALOGO));
    }

    public String texto() {
        return PaginaLancamentos.normalizar(dialogo.getText());
    }

    public void confirmar() {
        dialogo.findElement(By.xpath(".//button[normalize-space()='Confirmar']")).click();
        esperarFechar();
    }

    public void cancelar() {
        dialogo.findElement(By.xpath(".//button[normalize-space()='Cancelar']")).click();
        esperarFechar();
    }

    private void esperarFechar() {
        espera.until(ExpectedConditions.invisibilityOfElementLocated(DIALOGO));
    }

    public boolean aberto() {
        return !driver.findElements(DIALOGO).isEmpty();
    }
}
