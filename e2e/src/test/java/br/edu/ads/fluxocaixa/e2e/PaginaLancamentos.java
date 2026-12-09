package br.edu.ads.fluxocaixa.e2e;

import java.time.LocalDate;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;

class PaginaLancamentos {

    private static final By FORMULARIO =
            By.cssSelector("form[aria-label='Novo lançamento']");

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

    private WebElement campo(WebElement formulario, String rotulo) {
        String id = formulario.findElement(
                By.xpath(".//label[normalize-space()='" + rotulo + "']")
        ).getDomAttribute("for");

        return formulario.findElement(By.id(id));
    }
}