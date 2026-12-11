package br.edu.ads.fluxocaixa.e2e.pages;

import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

/** Auxiliar para interações de formulário nos Page Objects sem alterar BaseE2ETest. */
final class AcoesFormulario {

    private AcoesFormulario() {
    }

    static void preencherData(WebDriver driver, WebElement campo, String dataIso) {
        ((JavascriptExecutor) driver).executeScript(
                "const el = arguments[0];"
                        + "Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set.call(el, arguments[1]);"
                        + "el.dispatchEvent(new Event('input', { bubbles: true }));",
                campo, dataIso);
    }
}
