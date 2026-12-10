package br.edu.ads.fluxocaixa.e2e.pages;

import java.time.Duration;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

public class DialogoConfirmacaoPage {
    private final WebDriverWait esperar;

    public DialogoConfirmacaoPage(WebDriver driver) {
        this.esperar = new WebDriverWait(driver, Duration.ofSeconds(5));
    }

    public void confirmar() {
        esperar.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector("div[role='dialog']")))
                .findElement(By.xpath(".//button[normalize-space()='Confirmar']")).click();
    }

    public void cancelar() {
        esperar.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector("div[role='dialog']")))
                .findElement(By.xpath(".//button[normalize-space()='Cancelar']")).click();
    }
}
