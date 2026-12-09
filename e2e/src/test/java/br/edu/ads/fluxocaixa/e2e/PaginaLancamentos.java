package br.edu.ads.fluxocaixa.e2e;

import java.time.LocalDate;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;

class PaginaLancamentos {

    private static final By FORMULARIO =
            By.cssSelector("form[aria-label='Novo lançamento']");
    private static final By FILTROS =
            By.cssSelector("form[aria-label='Filtros']");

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

    void filtrarPorTipo(String tipo) {
        new Select(campo(formularioDeFiltros(), "Filtrar por tipo")).selectByValue(tipo);
    }

    void filtrarPorPeriodo(LocalDate inicio, LocalDate fim) {
        WebElement formulario = formularioDeFiltros();
        BaseE2ETest.preencherData(campo(formulario, "Data inicial"), inicio.toString());
        BaseE2ETest.preencherData(campo(formulario, "Data final"), fim.toString());
    }

    void limparFiltros() {
        formularioDeFiltros().findElement(
                By.xpath(".//button[normalize-space()='Limpar filtros']")
        ).click();
    }

    private WebElement formularioDeFiltros() {
        return BaseE2ETest.esperar()
                .until(ExpectedConditions.visibilityOfElementLocated(FILTROS));
    }
}