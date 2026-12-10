package br.edu.ads.fluxocaixa.e2e.pages;

import java.time.Duration;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;

import br.edu.ads.fluxocaixa.e2e.BaseE2ETest;

public class DialogoEdicaoPage {
    private final WebDriverWait esperar;

    public DialogoEdicaoPage(WebDriver driver) {
        this.esperar = new WebDriverWait(driver, Duration.ofSeconds(5));
    }

    public WebElement dialogo() {
        return esperar.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector("div[role='dialog']")));
    }

    public void alterar(String descricao, String valor, String tipo,
                        String categoria, String data) {
        WebElement form = dialogo().findElement(By.cssSelector("form[aria-label='Editar lançamento']"));
        campo(form, "Descrição").clear();
        campo(form, "Descrição").sendKeys(descricao);
        campo(form, "Valor (R$)").clear();
        campo(form, "Valor (R$)").sendKeys(valor);
        new Select(campo(form, "Tipo")).selectByValue(tipo);
        new Select(campo(form, "Categoria")).selectByValue(categoria);
        BaseE2ETest.preencherData(campo(form, "Data"), data);
        form.findElement(By.xpath(".//button[@type='submit']")).click();
    }

    private WebElement campo(WebElement form, String textoDoLabel) {
        WebElement label = form.findElement(By.xpath(".//label[normalize-space()='" + textoDoLabel + "']"));
        return form.findElement(By.cssSelector("[id='" + label.getAttribute("for") + "']"));
    }
}
