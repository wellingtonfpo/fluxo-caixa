package br.edu.ads.fluxocaixa.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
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

@DataJpaTest
class LancamentoRepositoryTest {

    private static final Instant CRIADO_EM = Instant.parse("2026-12-09T12:00:00Z");
    private static final Sort ORDEM_DA_LISTAGEM = Sort.by(Sort.Order.desc("data"), Sort.Order.desc("id"));

    @Autowired
    private LancamentoRepository repository;

    private Lancamento salvar(String descricao, String valor, TipoLancamento tipo,
                              Categoria categoria, LocalDate data) {
        return repository.save(new Lancamento(descricao, new BigDecimal(valor), tipo, categoria, data, CRIADO_EM));
    }

    private BigDecimal totalDe(List<TotalPorCategoriaETipo> totais, Categoria categoria, TipoLancamento tipo) {
        return totais.stream()
                .filter(t -> t.categoria() == categoria && t.tipo() == tipo)
                .map(TotalPorCategoriaETipo::total)
                .findFirst()
                .orElseThrow();
    }

    @Test
    @DisplayName("RF-06: soma por tipo em tabela vazia devolve zero, não null")
    void deveDevolverZero_quandoNaoHaLancamentos() {
        assertThat(repository.somarPorTipo(TipoLancamento.ENTRADA)).isEqualByComparingTo("0");
        assertThat(repository.somarPorTipo(TipoLancamento.SAIDA)).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("RF-06: soma por tipo considera apenas lançamentos daquele tipo")
    void deveSomarApenasOTipoPedido() {
        salvar("Venda 1", "10.00", TipoLancamento.ENTRADA, Categoria.VENDAS, LocalDate.of(2026, 12, 1));
        salvar("Venda 2", "5.50", TipoLancamento.ENTRADA, Categoria.VENDAS, LocalDate.of(2026, 12, 2));
        salvar("Mercado", "3.00", TipoLancamento.SAIDA, Categoria.ALIMENTACAO, LocalDate.of(2026, 12, 3));

        assertThat(repository.somarPorTipo(TipoLancamento.ENTRADA)).isEqualByComparingTo("15.50");
        assertThat(repository.somarPorTipo(TipoLancamento.SAIDA)).isEqualByComparingTo("3.00");
    }

    @Test
    @DisplayName("RF-02: filtro combinado de tipo e período devolve só o que atende aos dois")
    void deveCombinarTipoEPeriodo() {
        salvar("Saída dentro", "10.00", TipoLancamento.SAIDA, Categoria.LAZER, LocalDate.of(2026, 12, 3));
        salvar("Saída fora", "10.00", TipoLancamento.SAIDA, Categoria.LAZER, LocalDate.of(2026, 11, 20));
        salvar("Entrada dentro", "10.00", TipoLancamento.ENTRADA, Categoria.VENDAS, LocalDate.of(2026, 12, 3));

        var spec = LancamentoSpecs.comFiltros(TipoLancamento.SAIDA, null,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));

        assertThat(repository.findAll(spec)).extracting(Lancamento::getDescricao)
                .containsExactly("Saída dentro");
    }

    @Test
    @DisplayName("RF-02: filtro por categoria devolve só a categoria pedida")
    void deveFiltrarPorCategoria() {
        salvar("Aluguel", "800.00", TipoLancamento.SAIDA, Categoria.MORADIA, LocalDate.of(2026, 12, 1));
        salvar("Cinema", "30.00", TipoLancamento.SAIDA, Categoria.LAZER, LocalDate.of(2026, 12, 2));

        var spec = LancamentoSpecs.comFiltros(null, Categoria.MORADIA, null, null);

        assertThat(repository.findAll(spec)).extracting(Lancamento::getDescricao)
                .containsExactly("Aluguel");
    }

    @Test
    @DisplayName("RF-02: dataInicio e dataFim são inclusivos")
    void deveIncluirExtremosDoPeriodo() {
        salvar("Antes", "10.00", TipoLancamento.ENTRADA, Categoria.VENDAS, LocalDate.of(2026, 11, 30));
        salvar("No início", "10.00", TipoLancamento.ENTRADA, Categoria.VENDAS, LocalDate.of(2026, 12, 1));
        salvar("No fim", "10.00", TipoLancamento.ENTRADA, Categoria.VENDAS, LocalDate.of(2026, 12, 5));
        salvar("Fora", "10.00", TipoLancamento.ENTRADA, Categoria.VENDAS, LocalDate.of(2026, 12, 6));

        var spec = LancamentoSpecs.comFiltros(null, null, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5));

        assertThat(repository.findAll(spec)).extracting(Lancamento::getDescricao)
                .containsExactlyInAnyOrder("No início", "No fim");
    }

    @Test
    @DisplayName("RF-02: sem filtros devolve todos os lançamentos")
    void deveDevolverTudo_quandoTodosOsFiltrosSaoNulos() {
        salvar("Um", "10.00", TipoLancamento.ENTRADA, Categoria.VENDAS, LocalDate.of(2026, 12, 1));
        salvar("Dois", "20.00", TipoLancamento.SAIDA, Categoria.LAZER, LocalDate.of(2026, 12, 2));
        salvar("Três", "30.00", TipoLancamento.ENTRADA, Categoria.SALARIO, LocalDate.of(2026, 12, 3));

        var spec = LancamentoSpecs.comFiltros(null, null, null, null);

        assertThat(repository.findAll(spec)).hasSize(3);
    }

    @Test
    @DisplayName("RN-07: com a mesma data, o lançamento de id maior vem primeiro")
    void deveDesempatarPorIdDecrescente_quandoDatasIguais() {
        salvar("Antigo", "10.00", TipoLancamento.ENTRADA, Categoria.VENDAS, LocalDate.of(2026, 12, 1));
        salvar("Primeiro do dia", "10.00", TipoLancamento.ENTRADA, Categoria.VENDAS, LocalDate.of(2026, 12, 5));
        salvar("Segundo do dia", "10.00", TipoLancamento.ENTRADA, Categoria.VENDAS, LocalDate.of(2026, 12, 5));

        Page<Lancamento> pagina = repository.findAll(LancamentoSpecs.comFiltros(null, null, null, null),
                PageRequest.of(0, 10, ORDEM_DA_LISTAGEM));

        assertThat(pagina.getContent()).extracting(Lancamento::getDescricao)
                .containsExactly("Segundo do dia", "Primeiro do dia", "Antigo");
    }

    @Test
    @DisplayName("RN-07: a última página pode ser parcial")
    void devePaginarComUltimaPaginaParcial() {
        for (int i = 0; i < 12; i++) {
            salvar("Lançamento " + i, "10.00", TipoLancamento.ENTRADA, Categoria.VENDAS,
                    LocalDate.of(2026, 12, 1).plusDays(i));
        }
        var spec = LancamentoSpecs.comFiltros(null, null, null, null);

        Page<Lancamento> primeira = repository.findAll(spec, PageRequest.of(0, 5, ORDEM_DA_LISTAGEM));
        Page<Lancamento> segunda = repository.findAll(spec, PageRequest.of(1, 5, ORDEM_DA_LISTAGEM));
        Page<Lancamento> terceira = repository.findAll(spec, PageRequest.of(2, 5, ORDEM_DA_LISTAGEM));

        assertThat(primeira.getContent()).hasSize(5);
        assertThat(segunda.getContent()).hasSize(5);
        assertThat(terceira.getContent()).hasSize(2);
        assertThat(terceira.getTotalPages()).isEqualTo(3);
        assertThat(terceira.getTotalElements()).isEqualTo(12);
        assertThat(primeira.getContent().get(0).getDescricao()).isEqualTo("Lançamento 11");
    }

    @Test
    @DisplayName("RN-06: totais agrupam por categoria e tipo e respeitam o período inclusivo")
    void deveAgruparPorCategoriaETipo_dentroDoPeriodo() {
        salvar("Antes do período", "100.00", TipoLancamento.ENTRADA, Categoria.VENDAS, LocalDate.of(2026, 11, 30));
        salvar("No início", "10.00", TipoLancamento.ENTRADA, Categoria.VENDAS, LocalDate.of(2026, 12, 1));
        salvar("Saída do meio", "2.00", TipoLancamento.SAIDA, Categoria.VENDAS, LocalDate.of(2026, 12, 3));
        salvar("No fim", "5.00", TipoLancamento.ENTRADA, Categoria.VENDAS, LocalDate.of(2026, 12, 5));
        salvar("Depois do período", "7.00", TipoLancamento.SAIDA, Categoria.MORADIA, LocalDate.of(2026, 12, 6));

        List<TotalPorCategoriaETipo> totais = repository.totaisPorCategoriaETipo(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5));

        assertThat(totais).hasSize(2);
        assertThat(totalDe(totais, Categoria.VENDAS, TipoLancamento.ENTRADA)).isEqualByComparingTo("15.00");
        assertThat(totalDe(totais, Categoria.VENDAS, TipoLancamento.SAIDA)).isEqualByComparingTo("2.00");
    }

    @Test
    @DisplayName("RN-06: totais sem período consideram todos os lançamentos")
    void deveConsiderarTodosOsLancamentos_quandoPeriodoNulo() {
        salvar("Venda antiga", "100.00", TipoLancamento.ENTRADA, Categoria.VENDAS, LocalDate.of(2020, 1, 10));
        salvar("Venda recente", "50.00", TipoLancamento.ENTRADA, Categoria.VENDAS, LocalDate.of(2026, 12, 1));
        salvar("Aluguel", "30.00", TipoLancamento.SAIDA, Categoria.MORADIA, LocalDate.of(2026, 12, 2));

        List<TotalPorCategoriaETipo> totais = repository.totaisPorCategoriaETipo(null, null);

        assertThat(totais).hasSize(2);
        assertThat(totalDe(totais, Categoria.VENDAS, TipoLancamento.ENTRADA)).isEqualByComparingTo("150.00");
        assertThat(totalDe(totais, Categoria.MORADIA, TipoLancamento.SAIDA)).isEqualByComparingTo("30.00");
    }
}
