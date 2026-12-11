package br.edu.ads.fluxocaixa.repository;

import static br.edu.ads.fluxocaixa.support.LancamentoBuilder.umaEntrada;
import static br.edu.ads.fluxocaixa.support.LancamentoBuilder.umaSaida;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.Lancamento;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;

/** T2 – consultas do repositório contra o H2 real (sem dublês). Cada teste roda numa transação desfeita no fim. */
@DataJpaTest
class LancamentoRepositoryTest {

    private static final LocalDate D1 = LocalDate.of(2026, 12, 1);
    private static final LocalDate D5 = LocalDate.of(2026, 12, 5);
    private static final LocalDate D10 = LocalDate.of(2026, 12, 10);
    private static final Sort ORDEM_RN07 = Sort.by(Sort.Order.desc("data"), Sort.Order.desc("id"));

    @Autowired
    private LancamentoRepository repositorio;

    private Lancamento salvar(Lancamento l) {
        return repositorio.saveAndFlush(l);
    }

    private List<Lancamento> buscar(TipoLancamento tipo, Categoria categoria, LocalDate inicio, LocalDate fim) {
        return repositorio.findAll(LancamentoSpecs.comFiltros(tipo, categoria, inicio, fim),
                PageRequest.of(0, 50, ORDEM_RN07)).getContent();
    }

    @Test
    @DisplayName("RF-02: sem filtros devolve todos os lançamentos")
    void deveDevolverTodos_quandoSemFiltros() {
        salvar(umaEntrada("10.00").comData(D1).build());
        salvar(umaSaida("5.00").comData(D5).build());

        assertThat(buscar(null, null, null, null)).hasSize(2);
    }

    @Test
    @DisplayName("RF-02: filtros de tipo e período combinados")
    void deveAplicarTipoEPeriodoJuntos() {
        salvar(umaEntrada("10.00").comDescricao("entrada dentro").comData(D5).build());
        salvar(umaSaida("5.00").comDescricao("saida dentro").comData(D5).build());
        salvar(umaEntrada("7.00").comDescricao("entrada fora").comData(D1).build());

        List<Lancamento> r = buscar(TipoLancamento.ENTRADA, null, LocalDate.of(2026, 12, 2), D10);

        assertThat(r).extracting(Lancamento::getDescricao).containsExactly("entrada dentro");
    }

    @Test
    @DisplayName("RF-02: dataInicio e dataFim são inclusivos")
    void deveIncluirOsExtremosDoPeriodo() {
        salvar(umaEntrada("1.00").comDescricao("antes").comData(D1.minusDays(1)).build());
        salvar(umaEntrada("1.00").comDescricao("inicio").comData(D1).build());
        salvar(umaEntrada("1.00").comDescricao("fim").comData(D5).build());
        salvar(umaEntrada("1.00").comDescricao("depois").comData(D5.plusDays(1)).build());

        List<Lancamento> r = buscar(null, null, D1, D5);

        assertThat(r).extracting(Lancamento::getDescricao).containsExactlyInAnyOrder("inicio", "fim");
    }

    @Test
    @DisplayName("RF-02: filtro por categoria")
    void deveFiltrarPorCategoria() {
        salvar(umaSaida("10.00").comCategoria(Categoria.LAZER).comDescricao("Cinema").build());
        salvar(umaSaida("10.00").comCategoria(Categoria.SAUDE).comDescricao("Farmácia").build());

        assertThat(buscar(null, Categoria.SAUDE, null, null)).extracting(Lancamento::getDescricao)
                .containsExactly("Farmácia");
    }

    @Test
    @DisplayName("RN-07: ordena por data desc e, no empate, por id desc")
    void deveOrdenarPorDataDescEIdDesc() {
        Lancamento a = salvar(umaEntrada("1.00").comDescricao("A dia 5").comData(D5).build());
        Lancamento b = salvar(umaEntrada("1.00").comDescricao("B dia 10").comData(D10).build());
        Lancamento c = salvar(umaEntrada("1.00").comDescricao("C dia 5").comData(D5).build());
        Lancamento d = salvar(umaEntrada("1.00").comDescricao("D dia 1").comData(D1).build());

        List<Lancamento> r = buscar(null, null, null, null);

        assertThat(c.getId()).isGreaterThan(a.getId());
        assertThat(r).extracting(Lancamento::getId).containsExactly(b.getId(), c.getId(), a.getId(), d.getId());
    }

    @Test
    @DisplayName("RN-07: última página parcial")
    void deveDevolverUltimaPaginaParcial() {
        for (int i = 1; i <= 12; i++) {
            salvar(umaEntrada("1.00").comDescricao("Lançamento " + i).comData(D1.plusDays(i % 9)).build());
        }

        Page<Lancamento> ultima = repositorio.findAll(LancamentoSpecs.comFiltros(null, null, null, null),
                PageRequest.of(2, 5, ORDEM_RN07));

        assertThat(ultima.getContent()).hasSize(2);
        assertThat(ultima.getTotalElements()).isEqualTo(12);
        assertThat(ultima.getTotalPages()).isEqualTo(3);
        assertThat(ultima.isLast()).isTrue();
    }

    @Test
    @DisplayName("RN-04: soma por tipo em tabela vazia devolve zero, não null")
    void deveSomarZero_quandoTabelaVazia() {
        assertThat(repositorio.somaBrutaPorTipo(TipoLancamento.ENTRADA)).isNull();
        assertThat(repositorio.somarPorTipo(TipoLancamento.ENTRADA)).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(repositorio.somarPorTipo(TipoLancamento.SAIDA)).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("RN-04: soma por tipo considera apenas o tipo pedido")
    void deveSomarApenasOTipoPedido() {
        salvar(umaEntrada("100.10").build());
        salvar(umaEntrada("0.20").build());
        salvar(umaSaida("50.00").build());

        assertThat(repositorio.somarPorTipo(TipoLancamento.ENTRADA)).isEqualByComparingTo("100.30");
        assertThat(repositorio.somarPorTipo(TipoLancamento.SAIDA)).isEqualByComparingTo("50.00");
    }

    @Test
    @DisplayName("RF-06: totais agrupados por categoria e tipo, sem período")
    void deveAgruparTotaisPorCategoriaETipo() {
        salvar(umaEntrada("10.00").comCategoria(Categoria.VENDAS).comData(D1).build());
        salvar(umaEntrada("5.50").comCategoria(Categoria.VENDAS).comData(D5).build());
        salvar(umaSaida("3.00").comCategoria(Categoria.VENDAS).comData(D5).build());
        salvar(umaSaida("20.00").comCategoria(Categoria.MORADIA).comData(D10).build());

        List<TotalPorCategoriaETipo> r = repositorio.totaisPorCategoriaETipo(null, null);

        assertThat(r).extracting(TotalPorCategoriaETipo::categoria, TotalPorCategoriaETipo::tipo,
                t -> t.total().setScale(2).toPlainString())
                .containsExactlyInAnyOrder(
                        tuple(Categoria.VENDAS, TipoLancamento.ENTRADA, "15.50"),
                        tuple(Categoria.VENDAS, TipoLancamento.SAIDA, "3.00"),
                        tuple(Categoria.MORADIA, TipoLancamento.SAIDA, "20.00"));
    }

    @Test
    @DisplayName("RF-06: totais por categoria respeitam o período com extremos inclusivos")
    void deveLimitarTotaisAoPeriodoInclusivo() {
        salvar(umaEntrada("10.00").comCategoria(Categoria.VENDAS).comData(D1).build());
        salvar(umaEntrada("20.00").comCategoria(Categoria.VENDAS).comData(D5).build());
        salvar(umaEntrada("40.00").comCategoria(Categoria.VENDAS).comData(D10).build());

        List<TotalPorCategoriaETipo> r = repositorio.totaisPorCategoriaETipo(D1, D5);

        assertThat(r).singleElement()
                .satisfies(t -> assertThat(t.total()).isEqualByComparingTo("30.00"));
    }
}
