package br.edu.ads.fluxocaixa.e2e;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;

class DialogoExclusao {

    private static final By DIALOGO = By.cssSelector("[role='dialog']");

    void confirmar() {
        escolher("Confirmar");
    }

    void cancelar() {
        escolher("Cancelar");
    }

    private void escolher(String rotulo) {
        WebElement dialogo = BaseE2ETest.esperar()
                .until(ExpectedConditions.visibilityOfElementLocated(DIALOGO));

        dialogo.findElement(
                By.xpath(".//button[normalize-space()='" + rotulo + "']")
        ).click();

        BaseE2ETest.esperar()
                .until(ExpectedConditions.invisibilityOfElementLocated(DIALOGO));
    }
}