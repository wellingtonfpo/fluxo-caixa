package br.edu.ads.fluxocaixa.e2e.pages;

import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;

import br.edu.ads.fluxocaixa.e2e.BaseE2ETest;

public class PaginaLancamentosPage {
    private final WebDriver driver;
    private final WebDriverWait esperar;

    public PaginaLancamentosPage(WebDriver driver) {
        this.driver = driver;
        this.esperar = new WebDriverWait(driver, java.time.Duration.ofSeconds(5));
    }

    public void registrar(String descricao, String valor, String tipo,
                           String categoria, String data) {
        WebElement form = esperar.until(ExpectedConditions
                .presenceOfElementLocated(By.cssSelector("form[aria-label='Novo lançamento']")));
        campo(form, "Descrição").clear();
        campo(form, "Descrição").sendKeys(descricao);
        campo(form, "Valor (R$)").clear();
        campo(form, "Valor (R$)").sendKeys(valor);
        new Select(campo(form, "Tipo")).selectByValue(tipo);
        new Select(campo(form, "Categoria")).selectByValue(categoria);
        BaseE2ETest.preencherData(campo(form, "Data"), data);
        form.findElement(By.xpath(".//button[@type='submit']")).click();
    }

    public void filtrarPorTipoCorreto(String tipo) {
        WebElement form = esperar.until(ExpectedConditions
                .presenceOfElementLocated(By.cssSelector("form[aria-label='Filtros']")));
        WebElement select = form.findElement(By.xpath(".//label[normalize-space()='Filtrar por tipo']/following-sibling::select"));
        new Select(select).selectByValue(tipo);
    }

    public void filtrarPorPeriodo(String dataInicio, String dataFim) {
        WebElement form = esperar.until(ExpectedConditions
                .presenceOfElementLocated(By.cssSelector("form[aria-label='Filtros']")));
        List<WebElement> datas = form.findElements(By.cssSelector("input[type='date']"));
        BaseE2ETest.preencherData(datas.get(0), dataInicio);
        BaseE2ETest.preencherData(datas.get(1), dataFim);
    }

    public void limparFiltros() {
        WebElement form = esperar.until(ExpectedConditions
                .presenceOfElementLocated(By.cssSelector("form[aria-label='Filtros']")));
        form.findElement(By.xpath(".//button[normalize-space()='Limpar filtros']")).click();
    }

    public WebElement linhaComDescricao(String descricao) {
        return esperar.until(ExpectedConditions.visibilityOfElementLocated(By.xpath(
                "//tr[@data-testid='linha-lancamento'][.//td[normalize-space()='" + descricao + "']]")));
    }

    public void editar(String descricao) {
        linhaComDescricao(descricao).findElement(By.xpath(".//button[@aria-label='Editar " + descricao + "']")).click();
    }

    public void excluir(String descricao) {
        linhaComDescricao(descricao).findElement(By.xpath(".//button[@aria-label='Excluir " + descricao + "']")).click();
    }

    public String textoSaldo() {
        return esperar.until(ExpectedConditions
                .visibilityOfElementLocated(By.cssSelector("[data-testid='valor-saldo']"))).getText();
    }

    public String textoEntradas() {
        return driver.findElement(By.cssSelector("[data-testid='valor-entradas']")).getText();
    }

    public String textoSaidas() {
        return driver.findElement(By.cssSelector("[data-testid='valor-saidas']")).getText();
    }

    public List<WebElement> linhas() {
        return driver.findElements(By.cssSelector("[data-testid='linha-lancamento']"));
    }

    public String paginacao() {
        return driver.findElement(By.cssSelector("[data-testid='paginacao-info']")).getText();
    }

    public void paginaAnterior() {
        driver.findElement(By.xpath("//nav[@aria-label='Paginação']//button[normalize-space()='Anterior']")).click();
    }

    public void paginaProxima() {
        driver.findElement(By.xpath("//nav[@aria-label='Paginação']//button[normalize-space()='Próxima']")).click();
    }

    public WebElement campo(WebElement form, String textoDoLabel) {
        WebElement label = form.findElement(By.xpath(".//label[normalize-space()='" + textoDoLabel + "']"));
        return form.findElement(By.cssSelector("[id='" + label.getAttribute("for") + "']"));
    }

    public String mensagemSucesso() {
        return esperar.until(ExpectedConditions
                .visibilityOfElementLocated(By.cssSelector("[data-testid='mensagem-sucesso']"))).getText();
    }
}
