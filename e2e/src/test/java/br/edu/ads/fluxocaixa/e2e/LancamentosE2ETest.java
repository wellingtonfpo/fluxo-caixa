package br.edu.ads.fluxocaixa.e2e;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;

import static org.assertj.core.api.Assertions.assertThat;

class LancamentosE2ETest extends BaseE2ETest {

    @Test
    void deveRegistrarEntrada() {
        By mensagemListaVazia = By.xpath(
                "//p[normalize-space()='Nenhum lançamento encontrado.']"
        );

        String mensagem = esperar()
                .until(ExpectedConditions.visibilityOfElementLocated(mensagemListaVazia))
                .getText();

        assertThat(mensagem).isEqualTo("Nenhum lançamento encontrado.");

        new PaginaLancamentos().registrarLancamento(
                "Salário mensal", "350,50", "ENTRADA", "SALARIO",
                ApiE2E.hoje().minusDays(1)
        );

        conferirListaESaldo(List.of("Salário mensal"), "R$ 350,50");
    }

    @Test
    void deveRegistrarSaida() {
        LocalDate data = ApiE2E.hoje().minusDays(1);

        ApiE2E.criarLancamento("Saldo inicial", "100.00", "ENTRADA", "SALARIO", data);
        driver.navigate().refresh();

        new PaginaLancamentos().registrarLancamento(
                "Compra do mês", "25,50", "SAIDA", "ALIMENTACAO", data
        );

        By linhaDaSaida = By.xpath(
                "//table[@aria-label='Lançamentos']//tr[td[normalize-space()='Compra do mês']]"
        );
        String linhaExibida = esperar()
                .until(ExpectedConditions.visibilityOfElementLocated(linhaDaSaida))
                .getText()
                .replace('\u00a0', ' ');

        assertThat(linhaExibida).contains("Saída", "-R$ 25,50");
        conferirListaESaldo(List.of("Compra do mês", "Saldo inicial"), "R$ 74,50");
    }

    @Test
    void deveRecusarSaidaSemSaldo() {
        LocalDate data = ApiE2E.hoje().minusDays(1);

        ApiE2E.criarLancamento("Saldo inicial", "100.00", "ENTRADA", "SALARIO", data);
        driver.navigate().refresh();

        new PaginaLancamentos().registrarLancamento(
                "Saída acima do saldo", "100,01", "SAIDA", "ALIMENTACAO", data
        );

        By alerta = By.cssSelector("form[aria-label='Novo lançamento'] [role='alert']");
        String erro = esperar()
                .until(ExpectedConditions.visibilityOfElementLocated(alerta))
                .getText();

        assertThat(erro).isEqualTo("A operação deixaria o saldo negativo.");

        driver.navigate().refresh();
        conferirListaESaldo(List.of("Saldo inicial"), "R$ 100,00");
    }

    @Test
    void deveFiltrarPorTipoEPeriodoELimpar() {
        LocalDate dia = ApiE2E.hoje().minusDays(2);

        ApiE2E.criarLancamento("Receita do período", "100.00", "ENTRADA", "SALARIO", dia);
        ApiE2E.criarLancamento(
                "Despesa antiga", "10.00", "SAIDA", "ALIMENTACAO", dia.minusDays(1)
        );
        ApiE2E.criarLancamento("Despesa do período", "20.00", "SAIDA", "ALIMENTACAO", dia);
        ApiE2E.criarLancamento(
                "Despesa recente", "5.00", "SAIDA", "ALIMENTACAO", dia.plusDays(1)
        );
        driver.navigate().refresh();

        PaginaLancamentos pagina = new PaginaLancamentos();
        List<String> listaCompleta = List.of(
                "Despesa recente", "Despesa do período", "Receita do período", "Despesa antiga"
        );
        conferirListaESaldo(listaCompleta, "R$ 65,00");

        pagina.filtrarPorTipo("ENTRADA");
        conferirListaESaldo(List.of("Receita do período"), "R$ 65,00");

        pagina.filtrarPorTipo("SAIDA");
        conferirListaESaldo(
                List.of("Despesa recente", "Despesa do período", "Despesa antiga"),
                "R$ 65,00"
        );

        pagina.filtrarPorPeriodo(dia, dia);
        conferirListaESaldo(List.of("Despesa do período"), "R$ 80,00");

        pagina.limparFiltros();
        conferirListaESaldo(listaCompleta, "R$ 65,00");
    }

    @Test
    void deveEditarLancamento() {
        LocalDate data = ApiE2E.hoje().minusDays(1);

        ApiE2E.criarLancamento("Receita original", "100.00", "ENTRADA", "SALARIO", data);
        driver.navigate().refresh();

        new PaginaLancamentos().editarLancamento(
                "Receita original", "Receita revisada", "145,25"
        );

        conferirListaESaldo(List.of("Receita revisada"), "R$ 145,25");

        By linhaEditada = By.xpath(
                "//table[@aria-label='Lançamentos']//tr[td[normalize-space()='Receita revisada']]"
        );
        String linhaExibida = esperar()
                .until(ExpectedConditions.visibilityOfElementLocated(linhaEditada))
                .getText()
                .replace('\u00a0', ' ');

        assertThat(linhaExibida).contains("R$ 145,25");
    }

    @Test
    void deveExcluirAposConfirmacao() {
        LocalDate data = ApiE2E.hoje().minusDays(1);

        ApiE2E.criarLancamento("Receita removível", "75.00", "ENTRADA", "SALARIO", data);
        driver.navigate().refresh();
        conferirListaESaldo(List.of("Receita removível"), "R$ 75,00");

        new PaginaLancamentos().abrirExclusao("Receita removível").confirmar();

        By mensagemListaVazia = By.xpath(
                "//p[normalize-space()='Nenhum lançamento encontrado.']"
        );
        esperar().until(ExpectedConditions.visibilityOfElementLocated(mensagemListaVazia));
        conferirListaESaldo(List.of(), "R$ 0,00");
    }

    @Test
    void deveManterAoCancelarExclusao() {
        LocalDate data = ApiE2E.hoje().minusDays(1);

        ApiE2E.criarLancamento("Receita mantida", "75.00", "ENTRADA", "SALARIO", data);
        driver.navigate().refresh();

        new PaginaLancamentos().abrirExclusao("Receita mantida").cancelar();
        driver.navigate().refresh();

        conferirListaESaldo(List.of("Receita mantida"), "R$ 75,00");
    }

    @Test
    void deveBloquearAcoesDeLancamentoFechado() {
        LocalDate data = ApiE2E.hoje().minusDays(31);
        String descricao = "Receita fechada";

        ApiE2E.criarLancamento(descricao, "50.00", "ENTRADA", "SALARIO", data);
        driver.navigate().refresh();

        PaginaLancamentos pagina = new PaginaLancamentos();

        for (String acao : List.of("Editar", "Excluir")) {
            WebElement botao = pagina.botaoDaLinha(acao, descricao);

            assertThat(botao.isEnabled())
                    .as("Botão %s do lançamento fechado", acao)
                    .isFalse();
            assertThat(botao.getDomAttribute("title"))
                    .contains("mais de 30 dias");
        }
    }

    @Test
    void deveNavegarEntrePaginas() {
        LocalDate data = ApiE2E.hoje().minusDays(1);

        for (int numero = 1; numero <= 11; numero++) {
            ApiE2E.criarLancamento("Receita " + numero, "1.00", "ENTRADA", "SALARIO", data);
        }
        driver.navigate().refresh();

        PaginaLancamentos pagina = new PaginaLancamentos();
        List<String> primeiraPagina = IntStream.iterate(11, numero -> numero - 1)
                .limit(10)
                .mapToObj(numero -> "Receita " + numero)
                .toList();

        conferirListaESaldo(primeiraPagina, "R$ 11,00");
        assertThat(pagina.textoDaPaginacao()).isEqualTo("Página 1 de 2");
        assertThat(pagina.botaoPaginacaoHabilitado("Anterior")).isFalse();

        pagina.mudarPagina("Próxima");

        conferirListaESaldo(List.of("Receita 1"), "R$ 11,00");
        assertThat(pagina.textoDaPaginacao()).isEqualTo("Página 2 de 2");
        assertThat(pagina.botaoPaginacaoHabilitado("Próxima")).isFalse();

        pagina.mudarPagina("Anterior");

        conferirListaESaldo(primeiraPagina, "R$ 11,00");
        assertThat(pagina.textoDaPaginacao()).isEqualTo("Página 1 de 2");
    }

    private void conferirListaESaldo(List<String> descricoesEsperadas, String saldoEsperado) {
        By descricoes = By.cssSelector("[data-testid='linha-lancamento'] td:nth-child(2)");
        By saldo = By.cssSelector("[data-testid='valor-saldo']");

        esperar()
                .ignoring(StaleElementReferenceException.class)
                .withMessage(() -> "Esperava a lista " + descricoesEsperadas
                        + " e o saldo " + saldoEsperado)
                .until(navegador -> {
                    List<String> descricoesExibidas = navegador.findElements(descricoes).stream()
                            .map(WebElement::getText)
                            .toList();
                    String saldoExibido = navegador.findElement(saldo)
                            .getText()
                            .replace('\u00a0', ' ');

                    return descricoesExibidas.equals(descricoesEsperadas)
                            && saldoExibido.equals(saldoEsperado);
                });
    }
}