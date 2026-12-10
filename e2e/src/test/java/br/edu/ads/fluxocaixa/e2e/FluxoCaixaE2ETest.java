package br.edu.ads.fluxocaixa.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import br.edu.ads.fluxocaixa.e2e.paginas.DialogoConfirmacao;
import br.edu.ads.fluxocaixa.e2e.paginas.PaginaLancamentos;

/**
 * T7: navegador real, front-end, back-end e banco juntos. A base é zerada antes de cada teste pela
 * BaseE2ETest; a massa de dados é criada pela API (ApiE2E) e a página é reaberta em seguida.
 * Sem Thread.sleep: toda espera é explícita, pelo Page Object.
 */
class FluxoCaixaE2ETest extends BaseE2ETest {

    private static final LocalDate HOJE = ApiE2E.hoje();

    private PaginaLancamentos pagina;

    @BeforeEach
    void criarPageObject() {
        pagina = new PaginaLancamentos(driver, esperar(), URL_FRONT);
    }

    private static void criar(String descricao, String valor, String tipo, String categoria, LocalDate data) {
        ApiE2E.criarLancamento(descricao, valor, tipo, categoria, data);
    }

    @Test
    @DisplayName("RF-01/RF-07: registrar uma entrada atualiza a lista e o resumo")
    void deveRegistrarEntrada_eAtualizarListaEResumo() {
        pagina.abrir();
        assertThat(pagina.listaVazia()).isTrue();

        pagina.registrar("Salário de dezembro", "3500,00", "Entrada", "Salário", HOJE.toString());

        assertThat(pagina.mensagemSucesso()).isEqualTo("Lançamento registrado com sucesso.");
        pagina.esperarLinhas(1).esperarSaldo("R$ 3.500,00");
        assertThat(pagina.descricoes()).containsExactly("Salário de dezembro");
        assertThat(pagina.totalEntradas()).isEqualTo("R$ 3.500,00");
    }

    @Test
    @DisplayName("RF-01: registrar uma saída diminui o saldo e aparece com sinal negativo")
    void deveRegistrarSaida_eDiminuirSaldo() {
        criar("Salário", "1000.00", "ENTRADA", "SALARIO", HOJE);
        pagina.abrir().esperarSaldo("R$ 1.000,00");

        pagina.registrar("Aluguel", "400,00", "Saída", "Moradia", HOJE.toString());

        pagina.esperarLinhas(2).esperarSaldo("R$ 600,00");
        assertThat(pagina.totalSaidas()).isEqualTo("R$ 400,00");
        assertThat(pagina.valorDaLinha("Aluguel")).isEqualTo("-R$ 400,00");
    }

    @Test
    @DisplayName("RN-04: saída maior que o saldo mostra saldo insuficiente e não altera a lista")
    void deveRecusarSaida_quandoSaldoFicariaNegativo() {
        criar("Salário", "100.00", "ENTRADA", "SALARIO", HOJE);
        pagina.abrir().esperarLinhas(1);

        pagina.registrar("Viagem", "100,01", "Saída", "Lazer", HOJE.toString());

        assertThat(pagina.erroDoFormulario()).isEqualTo("A operação deixaria o saldo negativo.");
        assertThat(pagina.descricoes()).containsExactly("Salário");
        assertThat(pagina.saldo()).isEqualTo("R$ 100,00");
    }

    @Test
    @DisplayName("RN-01 a RN-03: formulário inválido mostra erros por campo e não cria lançamento")
    void deveMostrarErrosPorCampo_quandoFormularioInvalido() {
        pagina.abrir();

        pagina.enviarFormularioVazio();

        assertThat(pagina.erroDoCampo("descricao")).isEqualTo("deve ter entre 3 e 100 caracteres");
        assertThat(pagina.erroDoCampo("valor")).isEqualTo("é obrigatório");
        assertThat(pagina.erroDoCampo("tipo")).isEqualTo("é obrigatório");
        assertThat(pagina.erroDoCampo("categoria")).isEqualTo("é obrigatória");
        assertThat(pagina.erroDoCampo("data")).isEqualTo("é obrigatória");

        pagina.registrar("Bônus", "0", "Entrada", "Outros", HOJE.toString());

        pagina.esperarErroDoCampo("valor", "deve ser maior que zero");
        assertThat(pagina.campoTemErro("descricao")).isFalse();
        pagina.abrir();
        assertThat(pagina.listaVazia()).isTrue();
    }

    @Test
    @DisplayName("RF-02: filtrar por tipo e por período e depois limpar os filtros")
    void deveFiltrarPorTipoEPeriodo_eLimparFiltros() {
        criar("Salário", "3000.00", "ENTRADA", "SALARIO", HOJE.minusDays(10));
        criar("Aluguel", "1000.00", "SAIDA", "MORADIA", HOJE.minusDays(5));
        criar("Cinema", "50.00", "SAIDA", "LAZER", HOJE);
        pagina.abrir().esperarLinhas(3);

        pagina.filtrarPorTipo("Saída");
        pagina.esperarDescricoes(List.of("Cinema", "Aluguel"));

        pagina.filtrarPorPeriodo(HOJE.minusDays(6).toString(), HOJE.minusDays(1).toString());
        pagina.esperarDescricoes(List.of("Aluguel"));
        pagina.esperarSaldo("-R$ 1.000,00");

        pagina.limparFiltros();
        pagina.esperarDescricoes(List.of("Cinema", "Aluguel", "Salário")).esperarSaldo("R$ 1.950,00");
    }

    @Test
    @DisplayName("RF-04: editar um lançamento mostra os novos valores na tabela e no resumo")
    void deveEditarLancamento_eAtualizarTabelaEResumo() {
        criar("Salário", "1000.00", "ENTRADA", "SALARIO", HOJE);
        pagina.abrir().esperarLinhas(1);

        pagina.editar("Salário").alterarESalvar("Salário revisado", "1500,50");

        assertThat(pagina.mensagemSucesso()).isEqualTo("Lançamento atualizado com sucesso.");
        pagina.esperarDescricoes(List.of("Salário revisado")).esperarSaldo("R$ 1.500,50");
        assertThat(pagina.valorDaLinha("Salário revisado")).isEqualTo("R$ 1.500,50");
    }

    @Test
    @DisplayName("RF-05: excluir com confirmação remove o lançamento e atualiza o resumo")
    void deveExcluirLancamento_aposConfirmacao() {
        criar("Salário", "1000.00", "ENTRADA", "SALARIO", HOJE);
        criar("Cinema", "50.00", "SAIDA", "LAZER", HOJE);
        pagina.abrir().esperarLinhas(2);

        DialogoConfirmacao dialogo = pagina.excluir("Cinema");
        assertThat(dialogo.texto()).contains("Cinema");
        dialogo.confirmar();

        assertThat(pagina.mensagemSucesso()).isEqualTo("Lançamento excluído com sucesso.");
        pagina.esperarDescricoes(List.of("Salário")).esperarSaldo("R$ 1.000,00");
    }

    @Test
    @DisplayName("RF-05: cancelar a exclusão mantém o lançamento")
    void deveManterLancamento_quandoExclusaoCancelada() {
        criar("Salário", "1000.00", "ENTRADA", "SALARIO", HOJE);
        pagina.abrir().esperarLinhas(1);

        DialogoConfirmacao dialogo = pagina.excluir("Salário");
        dialogo.cancelar();

        assertThat(dialogo.aberto()).isFalse();
        pagina.abrir().esperarLinhas(1);
        assertThat(pagina.descricoes()).containsExactly("Salário");
    }

    @Test
    @DisplayName("RN-05: lançamento com mais de 30 dias aparece com Editar e Excluir desabilitados")
    void deveDesabilitarAcoes_quandoLancamentoTemMaisDe30Dias() {
        // 35 dias, e não 31, para não depender do fuso do navegador perto da meia-noite.
        criar("Antigo", "100.00", "ENTRADA", "OUTROS", HOJE.minusDays(35));
        criar("Recente", "10.00", "ENTRADA", "OUTROS", HOJE);
        pagina.abrir().esperarLinhas(2);

        assertThat(pagina.botaoEditar("Antigo").isEnabled()).isFalse();
        assertThat(pagina.botaoExcluir("Antigo").isEnabled()).isFalse();
        assertThat(pagina.botaoEditar("Antigo").getDomAttribute("title")).contains("mais de 30 dias");
        assertThat(pagina.botaoEditar("Recente").isEnabled()).isTrue();
        assertThat(pagina.botaoExcluir("Recente").isEnabled()).isTrue();
    }

    @Test
    @DisplayName("RN-07: navegar entre páginas com 11 lançamentos")
    void deveNavegarEntrePaginas_com11Lancamentos() {
        for (int i = 1; i <= 11; i++) {
            criar("Venda " + i, "10.00", "ENTRADA", "VENDAS", HOJE);
        }
        pagina.abrir().esperarLinhas(10);
        assertThat(pagina.infoPaginacao()).isEqualTo("Página 1 de 2");
        assertThat(pagina.descricoes().get(0)).isEqualTo("Venda 11");

        pagina.proximaPagina();

        pagina.esperarDescricoes(List.of("Venda 1"));
        assertThat(pagina.infoPaginacao()).isEqualTo("Página 2 de 2");
        assertThat(pagina.botaoProxima().isEnabled()).isFalse();

        pagina.paginaAnterior();
        pagina.esperarLinhas(10);
        assertThat(pagina.infoPaginacao()).isEqualTo("Página 1 de 2");
    }
}
