package br.edu.ads.fluxocaixa.repository;

import static br.edu.ads.fluxocaixa.support.LancamentoMother.lancamento;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.Lancamento;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;

/** T2: consultas do repositório e das Specifications contra o H2 real, sem dublês. */
@DataJpaTest
class LancamentoRepositoryTest {

    private static final LocalDate D1 = LocalDate.of(2026, 12, 1);
    private static final LocalDate D5 = LocalDate.of(2026, 12, 5);
    private static final LocalDate D10 = LocalDate.of(2026, 12, 10);
    private static final Sort ORDEM = Sort.by(Sort.Order.desc("data"), Sort.Order.desc("id"));

    @Autowired
    private LancamentoRepository repositorio;

    private Lancamento salvar(String descricao, TipoLancamento tipo, Categoria categoria, String valor,
                              LocalDate data) {
        return repositorio.saveAndFlush(lancamento(descricao, tipo, categoria, valor, data));
    }

    private Page<Lancamento> buscar(TipoLancamento tipo, Categoria categoria, LocalDate inicio, LocalDate fim,
                                    Pageable pagina) {
        return repositorio.findAll(LancamentoSpecs.comFiltros(tipo, categoria, inicio, fim), pagina);
    }

    private static Pageable pagina(int numero, int tamanho) {
        return PageRequest.of(numero, tamanho, ORDEM);
    }

    /** Salário (D1), Venda e Mercado (D5), Aluguel (D10). Entradas 3500.00, saídas 1200.00. */
    private void massaPadrao() {
        salvar("Salário", TipoLancamento.ENTRADA, Categoria.SALARIO, "3000.00", D1);
        salvar("Venda", TipoLancamento.ENTRADA, Categoria.VENDAS, "500.00", D5);
        salvar("Mercado", TipoLancamento.SAIDA, Categoria.ALIMENTACAO, "200.00", D5);
        salvar("Aluguel", TipoLancamento.SAIDA, Categoria.MORADIA, "1000.00", D10);
    }

    @Test
    @DisplayName("RF-02: filtros combinados de tipo e período trazem só o que atende aos dois")
    void deveCombinarFiltroDeTipoEPeriodo() {
        massaPadrao();

        Page<Lancamento> resultado = buscar(TipoLancamento.SAIDA, null, D5, D10, pagina(0, 10));

        assertThat(resultado.getContent()).extracting(Lancamento::getDescricao)
                .containsExactly("Aluguel", "Mercado");
    }

    @Test
    @DisplayName("RF-02: dataInicio e dataFim são inclusivas nos extremos")
    void deveIncluirExtremosDoPeriodo() {
        massaPadrao();

        Page<Lancamento> resultado = buscar(null, null, D1, D5, pagina(0, 10));

        assertThat(resultado.getContent()).extracting(Lancamento::getDescricao)
                .containsExactlyInAnyOrder("Salário", "Venda", "Mercado");
    }

    @Test
    @DisplayName("RF-02: período de um único dia (início = fim) traz os lançamentos daquele dia")
    void deveFiltrarPorUmUnicoDia() {
        massaPadrao();

        Page<Lancamento> resultado = buscar(null, null, D5, D5, pagina(0, 10));

        assertThat(resultado.getContent()).extracting(Lancamento::getDescricao)
                .containsExactlyInAnyOrder("Venda", "Mercado");
    }

    @Test
    @DisplayName("RF-02: filtro por categoria isolado")
    void deveFiltrarPorCategoria() {
        massaPadrao();

        Page<Lancamento> resultado = buscar(null, Categoria.MORADIA, null, null, pagina(0, 10));

        assertThat(resultado.getContent()).extracting(Lancamento::getDescricao).containsExactly("Aluguel");
    }

    @Test
    @DisplayName("RF-02: sem filtros, todos os lançamentos são devolvidos")
    void deveDevolverTodos_quandoSemFiltros() {
        massaPadrao();

        assertThat(buscar(null, null, null, null, pagina(0, 10)).getTotalElements()).isEqualTo(4);
    }

    @Test
    @DisplayName("RN-07: empate de data é desempatado por id decrescente")
    void deveOrdenarPorDataEIdDecrescentes() {
        Lancamento primeiro = salvar("Primeiro", TipoLancamento.ENTRADA, Categoria.OUTROS, "10.00", D5);
        Lancamento segundo = salvar("Segundo", TipoLancamento.ENTRADA, Categoria.OUTROS, "10.00", D5);
        Lancamento antigo = salvar("Antigo", TipoLancamento.ENTRADA, Categoria.OUTROS, "10.00", D1);
        Lancamento recente = salvar("Recente", TipoLancamento.ENTRADA, Categoria.OUTROS, "10.00", D10);

        Page<Lancamento> resultado = buscar(null, null, null, null, pagina(0, 10));

        assertThat(resultado.getContent()).extracting(Lancamento::getId)
                .containsExactly(recente.getId(), segundo.getId(), primeiro.getId(), antigo.getId());
    }

    @Test
    @DisplayName("RN-07: última página parcial traz só o restante")
    void deveDevolverUltimaPaginaParcial() {
        for (int i = 1; i <= 12; i++) {
            salvar("Item " + i, TipoLancamento.ENTRADA, Categoria.OUTROS, "1.00", D1.plusDays(i % 9));
        }

        Page<Lancamento> ultima = buscar(null, null, null, null, pagina(2, 5));

        assertThat(ultima.getTotalElements()).isEqualTo(12);
        assertThat(ultima.getTotalPages()).isEqualTo(3);
        assertThat(ultima.getContent()).hasSize(2);
        assertThat(ultima.isLast()).isTrue();
    }

    @Test
    @DisplayName("RN-04: soma por tipo em tabela vazia devolve zero, não null")
    void deveSomarZero_quandoTabelaVazia() {
        assertThat(repositorio.somaBrutaPorTipo(TipoLancamento.ENTRADA)).isNull();
        assertThat(repositorio.somarPorTipo(TipoLancamento.ENTRADA)).isNotNull().isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("RN-04: soma por tipo considera só o tipo pedido")
    void deveSomarApenasOTipoPedido() {
        massaPadrao();

        assertThat(repositorio.somarPorTipo(TipoLancamento.ENTRADA)).isEqualByComparingTo("3500.00");
        assertThat(repositorio.somarPorTipo(TipoLancamento.SAIDA)).isEqualByComparingTo("1200.00");
    }

    @Test
    @DisplayName("RN-06: totais por categoria e tipo agrupam e respeitam o período inclusivo")
    void deveAgruparTotaisPorCategoriaETipo_noPeriodo() {
        massaPadrao();
        salvar("Mercado 2", TipoLancamento.SAIDA, Categoria.ALIMENTACAO, "50.50", D5);

        List<TotalPorCategoriaETipo> totais = repositorio.totaisPorCategoriaETipo(D5, D5);

        assertThat(totais).hasSize(2);
        assertThat(totais).filteredOn(t -> t.categoria() == Categoria.ALIMENTACAO)
                .singleElement()
                .satisfies(t -> {
                    assertThat(t.tipo()).isEqualTo(TipoLancamento.SAIDA);
                    assertThat(t.total()).isEqualByComparingTo("250.50");
                });
    }

    @Test
    @DisplayName("RF-06: totais sem período consideram todos os lançamentos")
    void deveAgruparTodos_quandoSemPeriodo() {
        massaPadrao();

        assertThat(repositorio.totaisPorCategoriaETipo(null, null))
                .extracting(TotalPorCategoriaETipo::categoria)
                .containsExactlyInAnyOrder(Categoria.SALARIO, Categoria.VENDAS, Categoria.ALIMENTACAO,
                        Categoria.MORADIA);
    }

    @Test
    @DisplayName("RF-06: totais em tabela vazia devolvem lista vazia")
    void deveDevolverListaVazia_quandoSemLancamentos() {
        assertThat(repositorio.totaisPorCategoriaETipo(null, null)).isEmpty();
    }
}
