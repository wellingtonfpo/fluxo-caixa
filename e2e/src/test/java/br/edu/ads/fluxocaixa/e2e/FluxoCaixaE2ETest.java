package br.edu.ads.fluxocaixa.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import br.edu.ads.fluxocaixa.e2e.paginas.DialogoConfirmacao;
import br.edu.ads.fluxocaixa.e2e.paginas.PaginaPrincipal;

/**
 * Fluxos principais da aplicação pelo navegador (RF-07). Regras deste arquivo:
 * só esperas explícitas (nos Page Objects), nunca pausas fixas, e massa de dados
 * criada pela API ({@link ApiE2E}), não pela tela.
 *
 * <p>Os textos de moeda são comparados com espaço comum: o Page Object normaliza o espaço não
 * separável que o navegador usa entre "R$" e o número.
 */
class FluxoCaixaE2ETest extends BaseE2ETest {

    private static String hoje() {
        return ApiE2E.hoje().toString();
    }

    /** Abre a tela de novo: a base foi populada pela API depois que o navegador já tinha carregado. */
    private PaginaPrincipal abrirPagina() {
        driver.get(URL_FRONT);
        return new PaginaPrincipal(driver, esperar()).aguardarCarregar();
    }

    // ------------------------------------------------------------------ cenário 1

    @Test
    @DisplayName("RF-01/RF-06: registrar uma entrada atualiza lista e resumo")
    void deveAtualizarListaEResumo_quandoRegistrarEntrada() {
        var pagina = new PaginaPrincipal(driver, esperar()).aguardarCarregar();

        pagina.registrar("Salário", "1000,00", "Entrada", "Salário", hoje());

        assertThat(pagina.mensagemDeSucesso()).isEqualTo("Lançamento registrado com sucesso.");
        pagina.esperarQuantidadeDeLinhas(1);
        pagina.esperarEntradas("R$ 1.000,00");
        pagina.esperarSaldo("R$ 1.000,00");
    }

    // ------------------------------------------------------------------ cenário 2

    @Test
    @DisplayName("RF-01/RF-06: registrar uma saída diminui o saldo")
    void deveDiminuirSaldo_quandoRegistrarSaida() {
        ApiE2E.criarLancamento("Salário", "1000.00", "ENTRADA", "SALARIO", ApiE2E.hoje());
        var pagina = abrirPagina();
        pagina.esperarQuantidadeDeLinhas(1);

        pagina.registrar("Mercado", "250,00", "Saída", "Alimentação", hoje());

        pagina.esperarQuantidadeDeLinhas(2);
        pagina.esperarSaidas("R$ 250,00");
        pagina.esperarSaldo("R$ 750,00");
    }

    // ------------------------------------------------------------------ cenário 3

    @Test
    @DisplayName("RN-04: saída maior que o saldo mostra o erro e não cria linha")
    void deveMostrarErro_quandoSaidaDeixarSaldoNegativo() {
        ApiE2E.criarLancamento("Salário", "1000.00", "ENTRADA", "SALARIO", ApiE2E.hoje());
        var pagina = abrirPagina();
        pagina.esperarQuantidadeDeLinhas(1);

        pagina.registrar("Viagem", "1500,00", "Saída", "Lazer", hoje());

        assertThat(pagina.erroDoFormulario()).isEqualTo("A operação deixaria o saldo negativo.");
        assertThat(pagina.quantidadeDeLinhas()).isEqualTo(1);
        pagina.esperarSaldo("R$ 1.000,00");
    }

    // ------------------------------------------------------------------ cenário 4

    @Test
    @DisplayName("RN-01/RN-02: formulário vazio mostra erro em cada campo e não cria linha")
    void deveMostrarErrosPorCampo_quandoFormularioVazio() {
        var pagina = new PaginaPrincipal(driver, esperar()).aguardarCarregar();

        pagina.enviarNovo();

        assertThat(pagina.erroDoCampo("descricao")).contains("deve ter entre 3 e 100 caracteres");
        assertThat(pagina.erroDoCampo("valor")).contains("é obrigatório");
        assertThat(pagina.erroDoCampo("tipo")).contains("é obrigatório");
        assertThat(pagina.erroDoCampo("categoria")).contains("é obrigatória");
        assertThat(pagina.erroDoCampo("data")).contains("é obrigatória");
        assertThat(pagina.quantidadeDeLinhas()).isZero();
    }

    @Test
    @DisplayName("RN-02: valor zero é recusado e nenhuma linha é criada")
    void deveRecusarValorZero() {
        var pagina = new PaginaPrincipal(driver, esperar()).aguardarCarregar();

        pagina.registrar("Mercado", "0", "Saída", "Alimentação", hoje());

        assertThat(pagina.erroDoCampo("valor")).contains("deve ser maior que zero");
        assertThat(pagina.quantidadeDeLinhas()).isZero();
    }

    // ------------------------------------------------------------------ cenário 5

    @Test
    @DisplayName("RF-02: filtrar por tipo e por período e limpar os filtros")
    void deveFiltrarEDepoisLimparFiltros() {
        LocalDate hoje = ApiE2E.hoje();
        ApiE2E.criarLancamento("Salário", "1000.00", "ENTRADA", "SALARIO", hoje.minusDays(10));
        ApiE2E.criarLancamento("Mercado", "100.00", "SAIDA", "ALIMENTACAO", hoje.minusDays(5));
        ApiE2E.criarLancamento("Venda", "200.00", "ENTRADA", "VENDAS", hoje.minusDays(1));
        var pagina = abrirPagina();
        pagina.esperarQuantidadeDeLinhas(3);

        pagina.filtrarPorTipo("Saída");
        pagina.esperarQuantidadeDeLinhas(1);
        assertThat(pagina.temLinhaComDescricao("Mercado")).isTrue();

        pagina.limparFiltros();
        pagina.esperarQuantidadeDeLinhas(3);

        pagina.filtrarPorPeriodo(hoje.minusDays(6).toString(), hoje.toString());
        pagina.esperarQuantidadeDeLinhas(2);
        assertThat(pagina.temLinhaComDescricao("Salário")).isFalse();

        pagina.limparFiltros();
        pagina.esperarQuantidadeDeLinhas(3);
        assertThat(pagina.temLinhaComDescricao("Salário")).isTrue();
    }

    // ------------------------------------------------------------------ cenário 6

    @Test
    @DisplayName("RF-04: editar um lançamento atualiza a tabela e o resumo")
    void deveAtualizarTabelaEResumo_quandoEditarLancamento() {
        ApiE2E.criarLancamento("Salário", "1000.00", "ENTRADA", "SALARIO", ApiE2E.hoje());
        ApiE2E.criarLancamento("Mercado", "100.00", "SAIDA", "ALIMENTACAO", ApiE2E.hoje());
        var pagina = abrirPagina();
        pagina.esperarSaldo("R$ 900,00");

        pagina.abrirEdicao("Mercado");
        pagina.alterarNaEdicao("Supermercado", "300");
        pagina.salvarEdicao();

        pagina.aguardarFecharEdicao();
        assertThat(pagina.mensagemDeSucesso()).isEqualTo("Lançamento atualizado com sucesso.");
        pagina.esperarLinhaComDescricao("Supermercado");
        assertThat(pagina.temLinhaComDescricao("Mercado")).isFalse();
        pagina.esperarQuantidadeDeLinhas(2);
        pagina.esperarSaldo("R$ 700,00");
    }

    // ------------------------------------------------------------------ cenário 7

    @Test
    @DisplayName("RF-05: excluir com confirmação remove a linha e atualiza o resumo")
    void deveRemoverLinha_quandoConfirmarExclusao() {
        ApiE2E.criarLancamento("Salário", "1000.00", "ENTRADA", "SALARIO", ApiE2E.hoje());
        ApiE2E.criarLancamento("Mercado", "100.00", "SAIDA", "ALIMENTACAO", ApiE2E.hoje());
        var pagina = abrirPagina();
        pagina.esperarQuantidadeDeLinhas(2);

        DialogoConfirmacao dialogo = pagina.clicarExcluir("Mercado");
        assertThat(dialogo.mensagem()).contains("Mercado");
        dialogo.confirmar();

        dialogo.aguardarFechar();
        assertThat(pagina.mensagemDeSucesso()).isEqualTo("Lançamento excluído com sucesso.");
        pagina.esperarQuantidadeDeLinhas(1);
        assertThat(pagina.temLinhaComDescricao("Mercado")).isFalse();
        pagina.esperarSaldo("R$ 1.000,00");
    }

    @Test
    @DisplayName("RF-05: cancelar a exclusão mantém a linha")
    void deveManterLinha_quandoCancelarExclusao() {
        ApiE2E.criarLancamento("Salário", "1000.00", "ENTRADA", "SALARIO", ApiE2E.hoje());
        ApiE2E.criarLancamento("Mercado", "100.00", "SAIDA", "ALIMENTACAO", ApiE2E.hoje());
        var pagina = abrirPagina();
        pagina.esperarQuantidadeDeLinhas(2);

        DialogoConfirmacao dialogo = pagina.clicarExcluir("Mercado");
        dialogo.cancelar();

        dialogo.aguardarFechar();
        assertThat(pagina.quantidadeDeLinhas()).isEqualTo(2);
        assertThat(pagina.temLinhaComDescricao("Mercado")).isTrue();
        pagina.esperarSaldo("R$ 900,00");
    }

    // ------------------------------------------------------------------ cenário 8

    @Test
    @DisplayName("RN-05: lançamento antigo tem Editar e Excluir desabilitados, com o motivo no title")
    void deveDesabilitarEditarEExcluir_quandoLancamentoEstaFechado() {
        // 40 dias: claramente fechado. O limite exato (30/31) fica nos testes unitários, de relógio fixo,
        // porque perto da meia-noite o "hoje" do navegador e o do servidor podem divergir.
        ApiE2E.criarLancamento("Aluguel antigo", "500.00", "ENTRADA", "MORADIA", ApiE2E.hoje().minusDays(40));
        var pagina = abrirPagina();
        pagina.esperarQuantidadeDeLinhas(1);

        assertThat(pagina.botaoEditar("Aluguel antigo").isEnabled()).isFalse();
        assertThat(pagina.botaoExcluir("Aluguel antigo").isEnabled()).isFalse();
        assertThat(pagina.botaoEditar("Aluguel antigo").getDomAttribute("title")).contains("30 dias");
        assertThat(pagina.botaoExcluir("Aluguel antigo").getDomAttribute("title")).contains("30 dias");
    }

    // ------------------------------------------------------------------ cenário 9

    @Test
    @DisplayName("RN-07/RF-02: com 11 lançamentos há 2 páginas e a segunda tem 1 linha")
    void devePaginar_quandoHaOnzeLancamentos() {
        for (int i = 1; i <= 11; i++) {
            ApiE2E.criarLancamento("Entrada %02d".formatted(i), "10.00", "ENTRADA", "OUTROS", ApiE2E.hoje());
        }
        var pagina = abrirPagina();
        pagina.esperarPaginacao("Página 1 de 2");
        pagina.esperarQuantidadeDeLinhas(10);

        pagina.clicarProxima();

        pagina.esperarPaginacao("Página 2 de 2");
        pagina.esperarQuantidadeDeLinhas(1);
    }
}
