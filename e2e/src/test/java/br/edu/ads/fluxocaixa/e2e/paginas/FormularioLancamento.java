package br.edu.ads.fluxocaixa.e2e.paginas;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.Select;

/** Campos comuns aos formulários de cadastro e de edição, localizados pelos rótulos (label for). */
final class FormularioLancamento {

    private FormularioLancamento() {
    }

    /** Encontra o campo associado ao label com o texto dado, dentro do container informado. */
    static WebElement campoPorRotulo(WebElement container, String rotulo) {
        String id = container.findElement(By.xpath(".//label[normalize-space()=\"" + rotulo + "\"]")).getDomAttribute("for");
        return container.findElement(By.xpath(".//*[@id=\"" + id + "\"]"));
    }

    static void preencher(WebDriver driver, WebElement form, String descricao, String valor, String tipo,
                          String categoria, String dataIso) {
        if (descricao != null) {
            PaginaLancamentos.substituirTexto(campoPorRotulo(form, "Descrição"), descricao);
        }
        if (valor != null) {
            PaginaLancamentos.substituirTexto(campoPorRotulo(form, "Valor (R$)"), valor);
        }
        if (tipo != null) {
            new Select(campoPorRotulo(form, "Tipo")).selectByVisibleText(tipo);
        }
        if (categoria != null) {
            new Select(campoPorRotulo(form, "Categoria")).selectByVisibleText(categoria);
        }
        if (dataIso != null) {
            PaginaLancamentos.preencherData(driver, campoPorRotulo(form, "Data"), dataIso);
        }
    }
}
