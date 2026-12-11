package br.edu.ads.fluxocaixa.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.Lancamento;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;

@DataJpaTest
class LancamentoRepositoryIntegrationTest {
    @Autowired LancamentoRepository repository;

    private Lancamento salvar(String desc, String valor, TipoLancamento tipo, Categoria categoria, LocalDate data) {
        return repository.saveAndFlush(new Lancamento(desc, new BigDecimal(valor), tipo, categoria, data, Instant.parse("2026-12-01T12:00:00Z")));
    }

    @Test void buscaPorIdPersistido() {
        Lancamento salvo = salvar("Salário", "1000.00", TipoLancamento.ENTRADA, Categoria.SALARIO, LocalDate.of(2026, 12, 1));
        assertThat(repository.findById(salvo.getId())).get().extracting(Lancamento::getDescricao).isEqualTo("Salário");
    }

    @Test void filtraPorTipoECategoriaCombinados() {
        salvar("salário", "1000.00", TipoLancamento.ENTRADA, Categoria.SALARIO, LocalDate.of(2026, 12, 1));
        salvar("venda", "50.00", TipoLancamento.ENTRADA, Categoria.VENDAS, LocalDate.of(2026, 12, 1));
        var page = repository.findAll(LancamentoSpecs.comFiltros(TipoLancamento.ENTRADA, Categoria.SALARIO, null, null), PageRequest.of(0, 10));
        assertThat(page.getContent()).extracting(Lancamento::getDescricao).containsExactly("salário");
    }

    @Test void inicioEFimDoPeriodoSaoInclusivos() {
        LocalDate inicio = LocalDate.of(2026, 12, 10), fim = LocalDate.of(2026, 12, 20);
        salvar("início", "10.00", TipoLancamento.ENTRADA, Categoria.OUTROS, inicio);
        salvar("meio", "20.00", TipoLancamento.ENTRADA, Categoria.OUTROS, inicio.plusDays(1));
        salvar("fim", "30.00", TipoLancamento.ENTRADA, Categoria.OUTROS, fim);
        salvar("fora", "40.00", TipoLancamento.ENTRADA, Categoria.OUTROS, fim.plusDays(1));
        var page = repository.findAll(LancamentoSpecs.comFiltros(null, null, inicio, fim), PageRequest.of(0, 10));
        assertThat(page.getContent()).extracting(Lancamento::getDescricao).containsExactlyInAnyOrder("início", "meio", "fim");
    }

    @Test void listaOrdenaPorDataEIdDescendentesEmEmpate() {
        LocalDate data = LocalDate.of(2026, 12, 1);
        Lancamento primeiro = salvar("primeiro", "1.00", TipoLancamento.ENTRADA, Categoria.OUTROS, data);
        Lancamento segundo = salvar("segundo", "1.00", TipoLancamento.ENTRADA, Categoria.OUTROS, data);
        var page = repository.findAll(LancamentoSpecs.comFiltros(null, null, null, null), PageRequest.of(0, 10, Sort.by(Sort.Order.desc("data"), Sort.Order.desc("id"))));
        assertThat(page.getContent()).extracting(Lancamento::getId).containsExactly(segundo.getId(), primeiro.getId());
    }

    @Test void paginaComUltimaPaginaParcial() {
        for (int i = 0; i < 5; i++) salvar("item" + i, "1.00", TipoLancamento.ENTRADA, Categoria.OUTROS, LocalDate.of(2026, 12, i + 1));
        var page = repository.findAll(LancamentoSpecs.comFiltros(null, null, null, null), PageRequest.of(1, 3));
        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getTotalElements()).isEqualTo(5);
        assertThat(page.isLast()).isTrue();
    }

    @Test void somaTipoSemLancamentosDevolveZeroNuncaNulo() {
        assertThat(repository.somarPorTipo(TipoLancamento.ENTRADA)).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(repository.somarPorTipo(TipoLancamento.SAIDA)).isNotNull();
    }

    @Test void somaValoresDoTipo() {
        LocalDate data = LocalDate.of(2026, 12, 1);
        salvar("a", "10.25", TipoLancamento.ENTRADA, Categoria.OUTROS, data);
        salvar("b", "2.75", TipoLancamento.ENTRADA, Categoria.SALARIO, data);
        salvar("c", "5.00", TipoLancamento.SAIDA, Categoria.OUTROS, data);
        assertThat(repository.somarPorTipo(TipoLancamento.ENTRADA)).isEqualByComparingTo("13.00");
        assertThat(repository.somarPorTipo(TipoLancamento.SAIDA)).isEqualByComparingTo("5.00");
    }

    @Test void agrupaTotaisPorCategoriaETipo() {
        salvar("a", "10.00", TipoLancamento.ENTRADA, Categoria.SALARIO, LocalDate.of(2026, 12, 1));
        salvar("b", "5.00", TipoLancamento.ENTRADA, Categoria.SALARIO, LocalDate.of(2026, 12, 2));
        salvar("c", "3.00", TipoLancamento.SAIDA, Categoria.SALARIO, LocalDate.of(2026, 12, 2));
        List<TotalPorCategoriaETipo> totais = repository.totaisPorCategoriaETipo(null, null);
        assertThat(totais).hasSize(2);
        assertThat(totais).filteredOn(t -> t.tipo() == TipoLancamento.ENTRADA).singleElement().extracting(TotalPorCategoriaETipo::total).isEqualTo(new BigDecimal("15.00"));
    }
}
