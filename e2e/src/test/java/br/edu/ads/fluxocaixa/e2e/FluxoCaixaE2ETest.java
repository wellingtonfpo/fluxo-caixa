package br.edu.ads.fluxocaixa.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * T7 – navegador real + front-end + back-end (perfil e2e) + banco.
 * A massa de dados é criada pela API (ApiE2E); a tela é usada só para a ação sob teste.
 */
class FluxoCaixaE2ETest extends BaseE2ETest {

    private PaginaPrincipalPO pagina;
    private LocalDate hoje;

    @BeforeEach
    void abrirPagina() {
        hoje = ApiE2E.hoje();
        pagina = new PaginaPrincipalPO(driver).aguardarCarregamento();
    }

    @Test
    @DisplayName("Cenário 1 – RF-01/RF-06: registrar uma entrada atualiza lista e resumo")
    void deveRegistrarEntrada_eAtualizarListaEResumo() {
        pagina.formularioNovo()
                .descricao("Salário de dezembro").valor("3500,00").tipo("Entrada").categoria("Salário")
                .data(hoje.toString())
                .enviar("Registrar lançamento");

        assertThat(pagina.mensagemSucesso()).isEqualTo("Lançamento registrado com sucesso.");
        pagina.aguardarQuantidadeDeLinhas(1).aguardarCartao("valor-saldo", "R$ 3.500,00");
        assertThat(pagina.entradas()).isEqualTo("R$ 3.500,00");
        assertThat(pagina.textoDaLinha("Salário de dezembro")).contains("Salário", "Entrada", "R$ 3.500,00");
        assertThat(pagina.formularioNovo().valorDoCampo("Descrição")).isEmpty();
    }

    @Test
    @DisplayName("Cenário 2 – RF-01: registrar uma saída diminui o saldo e aparece com sinal negativo")
    void deveRegistrarSaida_eDiminuirSaldo() {
        ApiE2E.criarLancamento("Salário", "1000.00", "ENTRADA", "SALARIO", hoje);
        pagina.abrir().aguardarCartao("valor-saldo", "R$ 1.000,00");

        pagina.formularioNovo()
                .descricao("Mercado").valor("250,40").tipo("Saída").categoria("Alimentação").data(hoje.toString())
                .enviar("Registrar lançamento");

        pagina.aguardarQuantidadeDeLinhas(2).aguardarCartao("valor-saldo", "R$ 749,60");
        assertThat(pagina.saidas()).isEqualTo("R$ 250,40");
        assertThat(pagina.textoDaLinha("Mercado")).contains("-R$ 250,40");
    }

    @Test
    @DisplayName("Cenário 3 – RN-04: saída maior que o saldo mostra saldo insuficiente e não altera a lista")
    void deveMostrarSaldoInsuficiente_quandoSaidaMaiorQueOSaldo() {
        ApiE2E.criarLancamento("Salário", "100.00", "ENTRADA", "SALARIO", hoje);
        pagina.abrir().aguardarQuantidadeDeLinhas(1);
        FormularioLancamentoPO form = pagina.formularioNovo();

        form.descricao("Viagem").valor("100,01").tipo("Saída").categoria("Lazer").data(hoje.toString())
                .enviar("Registrar lançamento");

        assertThat(form.erroGeral()).isEqualTo("A operação deixaria o saldo negativo.");
        assertThat(pagina.linhas()).hasSize(1);
        assertThat(pagina.saldo()).isEqualTo("R$ 100,00");
    }

    @Test
    @DisplayName("Cenário 4 – RN-01/RN-02/RN-03: formulário inválido mostra erro por campo e não cria nada")
    void deveMostrarErrosPorCampo_quandoFormularioInvalido() {
        FormularioLancamentoPO form = pagina.formularioNovo();

        form.enviar("Registrar lançamento");

        assertThat(form.erroDoCampo("descricao")).isEqualTo("deve ter entre 3 e 100 caracteres");
        assertThat(form.erroDoCampo("valor")).isEqualTo("é obrigatório");
        assertThat(form.erroDoCampo("tipo")).isEqualTo("é obrigatório");
        assertThat(form.erroDoCampo("categoria")).isEqualTo("é obrigatória");
        assertThat(form.erroDoCampo("data")).isEqualTo("é obrigatória");

        form.descricao("Teste").valor("0").tipo("Entrada").categoria("Outros").data(hoje.toString())
                .enviar("Registrar lançamento");

        form.aguardarErroDoCampo("valor", "deve ser maior que zero");
        pagina.abrir().aguardarQuantidadeDeLinhas(0);
        assertThat(pagina.saldo()).isEqualTo("R$ 0,00");
    }

    @Test
    @DisplayName("Cenário 5 – RF-02: filtrar por tipo e por período e depois limpar os filtros")
    void deveFiltrarPorTipoEPeriodo_eLimparFiltros() {
        ApiE2E.criarLancamento("Salário", "3000.00", "ENTRADA", "SALARIO", hoje.minusDays(20));
        ApiE2E.criarLancamento("Aluguel antigo", "500.00", "SAIDA", "MORADIA", hoje.minusDays(15));
        ApiE2E.criarLancamento("Cinema", "40.00", "SAIDA", "LAZER", hoje.minusDays(2));
        pagina.abrir().aguardarQuantidadeDeLinhas(3);

        pagina.filtrarPorTipo("Saída").aguardarQuantidadeDeLinhas(2);
        pagina.filtrarPorPeriodo(hoje.minusDays(5).toString(), hoje.toString()).aguardarQuantidadeDeLinhas(1);

        assertThat(pagina.textoDaLinha("Cinema")).contains("-R$ 40,00");
        // o resumo respeita só o período: nenhuma entrada nos últimos 5 dias
        pagina.aguardarCartao("valor-saldo", "-R$ 40,00");

        pagina.limparFiltros().aguardarQuantidadeDeLinhas(3);
        assertThat(pagina.valorDoFiltro("Filtrar por tipo")).isEmpty();
        assertThat(pagina.valorDoFiltro("Data inicial")).isEmpty();
        pagina.aguardarCartao("valor-saldo", "R$ 2.460,00");
    }

    @Test
    @DisplayName("Cenário 6 – RF-04: editar um lançamento atualiza tabela e resumo")
    void deveEditarLancamento_eAtualizarTabelaEResumo() {
        ApiE2E.criarLancamento("Freela", "100.00", "ENTRADA", "VENDAS", hoje);
        pagina.abrir().aguardarQuantidadeDeLinhas(1);

        FormularioLancamentoPO edicao = pagina.editar("Freela");
        assertThat(edicao.valorDoCampo("Descrição")).isEqualTo("Freela");
        edicao.descricao("Freela site").valor("250,00").enviar("Salvar alterações");

        assertThat(pagina.mensagemSucesso()).isEqualTo("Lançamento atualizado com sucesso.");
        pagina.aguardarCartao("valor-saldo", "R$ 250,00");
        assertThat(pagina.textoDaLinha("Freela site")).contains("R$ 250,00");
    }

    @Test
    @DisplayName("Cenário 7 – RF-05: excluir com confirmação e cancelar a exclusão em outro caso")
    void deveExcluirComConfirmacao_eManterQuandoCancelado() {
        ApiE2E.criarLancamento("Salário", "1000.00", "ENTRADA", "SALARIO", hoje);
        ApiE2E.criarLancamento("Cinema", "40.00", "SAIDA", "LAZER", hoje);
        ApiE2E.criarLancamento("Pizza", "60.00", "SAIDA", "ALIMENTACAO", hoje);
        pagina.abrir().aguardarQuantidadeDeLinhas(3);

        DialogoConfirmacaoPO cancelado = pagina.excluir("Pizza");
        assertThat(cancelado.mensagem()).contains("Pizza");
        cancelado.cancelar();
        assertThat(pagina.linhas()).hasSize(3);

        pagina.excluir("Cinema").confirmar();

        assertThat(pagina.mensagemSucesso()).isEqualTo("Lançamento excluído com sucesso.");
        pagina.aguardarQuantidadeDeLinhas(2).aguardarCartao("valor-saldo", "R$ 940,00");
        pagina.abrir().aguardarQuantidadeDeLinhas(2);
    }

    @Test
    @DisplayName("Cenário 8 – RN-05: ações desabilitadas em lançamento com mais de 30 dias")
    void deveDesabilitarAcoes_quandoLancamentoTemMaisDe30Dias() {
        ApiE2E.criarLancamento("Antigo", "10.00", "ENTRADA", "OUTROS", hoje.minusDays(31));
        ApiE2E.criarLancamento("No limite", "10.00", "ENTRADA", "OUTROS", hoje.minusDays(30));
        pagina.abrir().aguardarQuantidadeDeLinhas(2);

        assertThat(pagina.botaoDaLinha("Editar", "Antigo").isEnabled()).isFalse();
        assertThat(pagina.botaoDaLinha("Excluir", "Antigo").isEnabled()).isFalse();
        assertThat(pagina.botaoDaLinha("Editar", "Antigo").getDomAttribute("title")).contains("mais de 30 dias");
        assertThat(pagina.botaoDaLinha("Editar", "No limite").isEnabled()).isTrue();
        assertThat(pagina.botaoDaLinha("Excluir", "No limite").isEnabled()).isTrue();
    }

    @Test
    @DisplayName("Cenário 9 – RN-07: navegar entre páginas com 11 lançamentos")
    void deveNavegarEntrePaginas_quandoOnzeLancamentos() {
        for (int i = 1; i <= 11; i++) {
            ApiE2E.criarLancamento("Lançamento " + i, "10.00", "ENTRADA", "VENDAS", hoje.minusDays(i));
        }
        pagina.abrir().aguardarQuantidadeDeLinhas(10).aguardarInfoPaginacao("Página 1 de 2");
        assertThat(pagina.botaoPaginacao("Anterior").isEnabled()).isFalse();

        pagina.proximaPagina().aguardarInfoPaginacao("Página 2 de 2").aguardarQuantidadeDeLinhas(1);
        assertThat(pagina.textoDaLinha("Lançamento 11")).isNotEmpty();
        assertThat(pagina.botaoPaginacao("Próxima").isEnabled()).isFalse();

        pagina.paginaAnterior().aguardarInfoPaginacao("Página 1 de 2").aguardarQuantidadeDeLinhas(10);
    }
}
