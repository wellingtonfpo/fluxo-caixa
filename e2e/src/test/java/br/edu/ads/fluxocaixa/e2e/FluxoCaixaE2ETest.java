package br.edu.ads.fluxocaixa.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.support.ui.ExpectedConditions;

import br.edu.ads.fluxocaixa.e2e.pages.DialogoConfirmacaoPage;
import br.edu.ads.fluxocaixa.e2e.pages.DialogoEdicaoPage;
import br.edu.ads.fluxocaixa.e2e.pages.PaginaLancamentosPage;

class FluxoCaixaE2ETest extends BaseE2ETest {

    private PaginaLancamentosPage pagina() {
        return new PaginaLancamentosPage(driver);
    }

    @Test
    @DisplayName("RF-07 / RF-01: registrar entrada atualizando lista e cartões de resumo")
    void deveRegistrarEntradaAtualizandoListaEResumo() {
        PaginaLancamentosPage pagina = pagina();
        pagina.registrar("Salário E2E", "500.00", "ENTRADA", "SALARIO",
                ApiE2E.hoje().toString());

        esperar().until(ExpectedConditions.visibilityOfElementLocated(
                By.xpath("//tr[@data-testid='linha-lancamento'][.//td[normalize-space()='Salário E2E']]")));
        assertThat(pagina.textoEntradas().replace("\u00A0", " ")).contains("500");
        assertThat(pagina.textoSaldo().replace("\u00A0", " ")).contains("500");
        assertThat(pagina.mensagemSucesso()).isEqualTo("Lançamento registrado com sucesso.");
    }

    @Test
    @DisplayName("RF-07 / RF-01: registrar saída reduzindo o saldo exibido")
    void deveRegistrarSaidaReducandoSaldo() {
        ApiE2E.criarLancamento("Saldo inicial", "200.00", "ENTRADA", "SALARIO", ApiE2E.hoje());
        driver.navigate().refresh();

        PaginaLancamentosPage pagina = pagina();
        pagina.registrar("Mercado E2E", "50.00", "SAIDA", "ALIMENTACAO",
                ApiE2E.hoje().toString());

        esperar().until(ExpectedConditions.textToBePresentInElementLocated(
                By.cssSelector("[data-testid='valor-saldo']"), "150"));
        assertThat(pagina.textoSaidas().replace("\u00A0", " ")).contains("50");
        assertThat(pagina.linhas()).hasSize(2);
    }

    @Test
    @DisplayName("RF-07 / RN-04: recusar saída maior que o saldo mantendo a lista inalterada")
    void deveRecusarSaidaMaiorQueSaldo() {
        ApiE2E.criarLancamento("Saldo inicial", "100.00", "ENTRADA", "SALARIO", ApiE2E.hoje());
        driver.navigate().refresh();

        PaginaLancamentosPage pagina = pagina();
        pagina.registrar("Saída excessiva", "101.00", "SAIDA", "ALIMENTACAO",
                ApiE2E.hoje().toString());

        String erro = esperar().until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector("[data-testid='erro-formulario']"))).getText();
        assertThat(erro).isNotBlank();
        assertThat(pagina.linhas()).hasSize(1);
    }

    @Test
    @DisplayName("RF-07 / RN-01 / RN-02: validar formulário inválido exibindo erros por campo sem criar registro")
    void deveValidarFormularioSemCriarRegistro() {
        PaginaLancamentosPage pagina = pagina();
        pagina.registrar("", "0", "", "", ApiE2E.hoje().toString());

        esperar().until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector("[data-testid='erro-descricao']")));
        assertThat(driver.findElements(By.cssSelector("[data-testid='erro-descricao']")).size()).isEqualTo(1);
        assertThat(driver.findElements(By.cssSelector("[data-testid='erro-valor']")).size()).isEqualTo(1);
        assertThat(driver.findElements(By.cssSelector("[data-testid='erro-tipo']")).size()).isEqualTo(1);
        assertThat(driver.findElements(By.cssSelector("[data-testid='erro-categoria']")).size()).isEqualTo(1);
        assertThat(pagina.linhas()).isEmpty();
    }

    @Test
    @DisplayName("RF-07 / RF-02: filtrar por tipo e período e depois limpar filtros")
    void deveFiltrarPorTipoEPorPeriodoELimparFiltros() {
        LocalDate hoje = ApiE2E.hoje();
        ApiE2E.criarLancamento("Entrada antiga", "100.00", "ENTRADA", "SALARIO",
                hoje.minusDays(10));
        ApiE2E.criarLancamento("Saída recente", "20.00", "SAIDA", "ALIMENTACAO",
                hoje.minusDays(5));
        driver.navigate().refresh();
        esperar().until(ExpectedConditions.numberOfElementsToBe(
                By.cssSelector("[data-testid='linha-lancamento']"), 2));

        PaginaLancamentosPage pagina = pagina();
        pagina.filtrarPorTipoCorreto("ENTRADA");
        esperar().until(ExpectedConditions.numberOfElementsToBe(
                By.cssSelector("[data-testid='linha-lancamento']"), 1));
        assertThat(pagina.linhaComDescricao("Entrada antiga")).isNotNull();

        pagina.limparFiltros();
        esperar().until(ExpectedConditions.numberOfElementsToBe(
                By.cssSelector("[data-testid='linha-lancamento']"), 2));

        pagina.filtrarPorPeriodo(hoje.minusDays(12).toString(), hoje.minusDays(8).toString());
        esperar().until(ExpectedConditions.numberOfElementsToBe(
                By.cssSelector("[data-testid='linha-lancamento']"), 1));
        assertThat(pagina.linhaComDescricao("Entrada antiga")).isNotNull();

        pagina.limparFiltros();
        esperar().until(ExpectedConditions.numberOfElementsToBe(
                By.cssSelector("[data-testid='linha-lancamento']"), 2));
        assertThat(pagina.linhas()).hasSize(2);
    }

    @Test
    @DisplayName("RF-07 / RF-04: editar lançamento pelo modal atualizando tabela e resumo")
    void deveEditarLancamentoViaModal() {
        ApiE2E.criarLancamento("Para editar", "100.00", "ENTRADA", "SALARIO", ApiE2E.hoje());
        driver.navigate().refresh();

        PaginaLancamentosPage pagina = pagina();
        pagina.editar("Para editar");
        new DialogoEdicaoPage(driver).alterar("Editado E2E", "120.00", "ENTRADA",
                "VENDAS", ApiE2E.hoje().toString());

        esperar().until(ExpectedConditions.visibilityOfElementLocated(
                By.xpath("//tr[@data-testid='linha-lancamento'][.//td[normalize-space()='Editado E2E']]")));
        assertThat(pagina.textoEntradas().replace("\u00A0", " ")).contains("120");
        assertThat(pagina.mensagemSucesso()).isEqualTo("Lançamento atualizado com sucesso.");
    }

    @Test
    @DisplayName("RF-07 / RF-05: excluir lançamento após confirmação no diálogo")
    void deveExcluirLancamentoAposConfirmacao() {
        ApiE2E.criarLancamento("Excluir confirmado", "100.00", "ENTRADA", "SALARIO", ApiE2E.hoje());
        driver.navigate().refresh();

        PaginaLancamentosPage pagina = pagina();
        pagina.excluir("Excluir confirmado");
        new DialogoConfirmacaoPage(driver).confirmar();

        esperar().until(ExpectedConditions.visibilityOfElementLocated(
                By.xpath("//*[normalize-space()='Nenhum lançamento encontrado.']")));
        assertThat(pagina.linhas()).isEmpty();
    }

    @Test
    @DisplayName("RF-07 / RF-05: manter lançamento quando cancelar a exclusão no diálogo")
    void deveManterLancamentoQuandoCancelarExclusao() {
        ApiE2E.criarLancamento("Excluir cancelado", "50.00", "ENTRADA", "VENDAS", ApiE2E.hoje());
        driver.navigate().refresh();

        PaginaLancamentosPage pagina = pagina();
        pagina.excluir("Excluir cancelado");
        new DialogoConfirmacaoPage(driver).cancelar();

        esperar().until(ExpectedConditions.invisibilityOfElementLocated(By.cssSelector("div[role='dialog']")));
        assertThat(pagina.linhaComDescricao("Excluir cancelado")).isNotNull();
        assertThat(pagina.linhas()).hasSize(1);
    }

    @Test
    @DisplayName("RF-07 / RN-05: desabilitar ações de edição e exclusão para lançamento com 31 dias")
    void deveDesabilitarAcoesCom31Dias() {
        ApiE2E.criarLancamento("Lançamento antigo", "100.00", "ENTRADA", "SALARIO",
                ApiE2E.hoje().minusDays(31));
        driver.navigate().refresh();

        PaginaLancamentosPage pagina = pagina();
        org.openqa.selenium.WebElement linha = pagina.linhaComDescricao("Lançamento antigo");
        org.openqa.selenium.WebElement botaoEditar = linha.findElement(By.xpath(".//button[@aria-label='Editar Lançamento antigo']"));
        org.openqa.selenium.WebElement botaoExcluir = linha.findElement(By.xpath(".//button[@aria-label='Excluir Lançamento antigo']"));
        assertThat(botaoEditar.isEnabled()).isFalse();
        assertThat(botaoEditar.getDomAttribute("title")).isNotBlank();
        assertThat(botaoExcluir.isEnabled()).isFalse();
        assertThat(botaoExcluir.getDomAttribute("title")).isNotBlank();
    }

    @Test
    @DisplayName("RF-07 / RN-07: navegar entre páginas com 11 ou mais lançamentos")
    void deveNavegarEntrePaginas() {
        LocalDate hoje = ApiE2E.hoje();
        for (int i = 1; i <= 11; i++) {
            ApiE2E.criarLancamento("Item " + i, "10.00", "ENTRADA", "OUTROS", hoje);
        }
        driver.navigate().refresh();

        PaginaLancamentosPage pagina = pagina();
        esperar().until(ExpectedConditions.textToBe(By.cssSelector("[data-testid='paginacao-info']"),
                "Página 1 de 2"));
        assertThat(pagina.paginacao()).isEqualTo("Página 1 de 2");

        pagina.paginaProxima();
        esperar().until(ExpectedConditions.textToBe(By.cssSelector("[data-testid='paginacao-info']"),
                "Página 2 de 2"));
        assertThat(pagina.paginacao()).isEqualTo("Página 2 de 2");

        pagina.paginaAnterior();
        esperar().until(ExpectedConditions.textToBe(By.cssSelector("[data-testid='paginacao-info']"),
                "Página 1 de 2"));
    }
}
