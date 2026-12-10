package br.edu.ads.fluxocaixa.e2e.paginas;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/** Page Object do diálogo de edição (role=dialog com o form "Editar lançamento"). */
public class DialogoEdicao {

    private static final By DIALOGO = By.cssSelector("div[role='dialog']");
    private static final By FORM = By.cssSelector("form[aria-label='Editar lançamento']");

    private final WebDriver driver;
    private final WebDriverWait espera;
    private final WebElement form;

    DialogoEdicao(WebDriver driver, WebDriverWait espera) {
        this.driver = driver;
        this.espera = espera;
        WebElement dialogo = espera.until(ExpectedConditions.visibilityOfElementLocated(DIALOGO));
        this.form = dialogo.findElement(FORM);
    }

    /** Altera os campos informados (null mantém o valor atual) e salva. */
    public void alterarESalvar(String descricao, String valor) {
        FormularioLancamento.preencher(driver, form, descricao, valor, null, null, null);
        form.findElement(By.xpath(".//button[normalize-space()='Salvar alterações']")).click();
        espera.until(ExpectedConditions.invisibilityOfElementLocated(DIALOGO));
    }
}
