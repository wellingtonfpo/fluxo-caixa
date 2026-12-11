package br.edu.ads.fluxocaixa.repository;

import static br.edu.ads.fluxocaixa.support.LancamentoTestData.HOJE;
import static br.edu.ads.fluxocaixa.support.LancamentoTestData.umaEntrada;
import static br.edu.ads.fluxocaixa.support.LancamentoTestData.umaSaida;
import static org.assertj.core.api.Assertions.assertThat;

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

@DataJpaTest
class LancamentoRepositoryTest {

    @Autowired
    private LancamentoRepository repository;

    @Test
    @DisplayName("RN-04: somarPorTipo deve retornar zero e somaBrutaPorTipo deve retornar null quando tabela estiver vazia")
    void deveRetornarZeroNaSomaPorTipoENullNaSomaBruta_quandoTabelaVazia() {
        // Act & Assert
        assertThat(repository.somaBrutaPorTipo(TipoLancamento.ENTRADA)).isNull();
        assertThat(repository.somaBrutaPorTipo(TipoLancamento.SAIDA)).isNull();
        assertThat(repository.somarPorTipo(TipoLancamento.ENTRADA)).isEqualByComparingTo("0.00");
        assertThat(repository.somarPorTipo(TipoLancamento.SAIDA)).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("RN-04: somarPorTipo deve acumular corretamente apenas lançamentos do tipo informado")
    void deveSomarApenasLancamentosDoTipoInformado() {
        // Arrange
        repository.saveAndFlush(umaEntrada().comValor("100.10").build());
        repository.saveAndFlush(umaEntrada().comValor("200.20").build());
        repository.saveAndFlush(umaSaida().comValor("50.05").build());
        repository.saveAndFlush(umaSaida().comValor("25.15").build());

        // Act
        BigDecimal totalEntradas = repository.somarPorTipo(TipoLancamento.ENTRADA);
        BigDecimal totalSaidas = repository.somarPorTipo(TipoLancamento.SAIDA);

        // Assert
        assertThat(totalEntradas).isEqualByComparingTo("300.30");
        assertThat(totalSaidas).isEqualByComparingTo("75.20");
    }

    @Test
    @DisplayName("RF-02: LancamentoSpecs sem filtros deve retornar todos os lançamentos persistidos")
    void deveRetornarTodosOsLancamentos_quandoNenhumFiltroForInformado() {
        // Arrange
        repository.saveAndFlush(umaEntrada().comDescricao("Salário").build());
        repository.saveAndFlush(umaSaida().comDescricao("Mercado").build());

        // Act
        List<Lancamento> resultados = repository.findAll(LancamentoSpecs.comFiltros(null, null, null, null));

        // Assert
        assertThat(resultados).hasSize(2);
    }

    @Test
    @DisplayName("RF-02: LancamentoSpecs deve combinar filtros de tipo, categoria e período")
    void deveFiltrarPorTipoCategoriaEPeriodoCombinados() {
        // Arrange
        LocalDate inicio = HOJE.minusDays(10);
        LocalDate fim = HOJE.minusDays(2);

        Lancamento alvo = repository.saveAndFlush(umaSaida()
                .comDescricao("Supermercado alvo")
                .comCategoria(Categoria.ALIMENTACAO)
                .comData(HOJE.minusDays(5))
                .build());
        repository.saveAndFlush(umaSaida()
                .comDescricao("Outra categoria")
                .comCategoria(Categoria.MORADIA)
                .comData(HOJE.minusDays(5))
                .build());
        repository.saveAndFlush(umaEntrada()
                .comDescricao("Entrada mesma categoria")
                .comCategoria(Categoria.ALIMENTACAO)
                .comData(HOJE.minusDays(5))
                .build());
        repository.saveAndFlush(umaSaida()
                .comDescricao("Fora do período")
                .comCategoria(Categoria.ALIMENTACAO)
                .comData(HOJE.minusDays(1))
                .build());

        // Act
        List<Lancamento> resultados = repository.findAll(
                LancamentoSpecs.comFiltros(TipoLancamento.SAIDA, Categoria.ALIMENTACAO, inicio, fim));

        // Assert
        assertThat(resultados)
                .extracting(Lancamento::getId)
                .containsExactly(alvo.getId());
    }

    @Test
    @DisplayName("RF-02: filtro de período deve considerar dataInicio e dataFim de forma inclusiva")
    void deveIncluirExtremosDeDataInicioEDataFimNoFiltro() {
        // Arrange
        LocalDate inicio = HOJE.minusDays(10);
        LocalDate fim = HOJE.minusDays(5);

        repository.saveAndFlush(umaEntrada().comDescricao("Antes").comData(inicio.minusDays(1)).build());
        Lancamento noInicio = repository.saveAndFlush(umaEntrada().comDescricao("No início").comData(inicio).build());
        Lancamento noMeio = repository.saveAndFlush(umaEntrada().comDescricao("No meio").comData(inicio.plusDays(2)).build());
        Lancamento noFim = repository.saveAndFlush(umaEntrada().comDescricao("No fim").comData(fim).build());
        repository.saveAndFlush(umaEntrada().comDescricao("Depois").comData(fim.plusDays(1)).build());

        // Act
        List<Lancamento> resultados = repository.findAll(
                LancamentoSpecs.comFiltros(null, null, inicio, fim));

        // Assert
        assertThat(resultados)
                .extracting(Lancamento::getId)
                .containsExactlyInAnyOrder(noInicio.getId(), noMeio.getId(), noFim.getId());
    }

    @Test
    @DisplayName("RN-07: listagem deve ordenar por data decrescente e desempatar por id decrescente")
    void deveOrdenarPorDataDecrescenteEDesempatarPorIdDecrescente() {
        // Arrange
        LocalDate dataRecente = HOJE.minusDays(1);
        LocalDate dataAnterior = HOJE.minusDays(3);

        Lancamento primeiroMesmaData = repository.saveAndFlush(
                umaEntrada().comDescricao("Primeiro na mesma data").comData(dataRecente).build());
        Lancamento segundoMesmaData = repository.saveAndFlush(
                umaEntrada().comDescricao("Segundo na mesma data").comData(dataRecente).build());
        Lancamento maisAntigo = repository.saveAndFlush(
                umaEntrada().comDescricao("Data anterior").comData(dataAnterior).build());

        Sort ordem = Sort.by(Sort.Order.desc("data"), Sort.Order.desc("id"));

        // Act
        List<Lancamento> resultados = repository.findAll(
                LancamentoSpecs.comFiltros(null, null, null, null), ordem);

        // Assert
        assertThat(resultados)
                .extracting(Lancamento::getId)
                .containsExactly(segundoMesmaData.getId(), primeiroMesmaData.getId(), maisAntigo.getId());
    }

    @Test
    @DisplayName("RF-02 / RN-07: paginação deve retornar última página parcial com metadados corretos")
    void devePaginarCorretamenteComUltimaPaginaParcial() {
        // Arrange
        for (int i = 1; i <= 12; i++) {
            repository.saveAndFlush(umaEntrada()
                    .comDescricao("Item " + i)
                    .comData(HOJE.minusDays(i))
                    .build());
        }
        PageRequest ultimaPagina = PageRequest.of(2, 5, Sort.by(Sort.Order.desc("data"), Sort.Order.desc("id")));

        // Act
        Page<Lancamento> pagina = repository.findAll(
                LancamentoSpecs.comFiltros(null, null, null, null), ultimaPagina);

        // Assert
        assertThat(pagina.getContent()).hasSize(2);
        assertThat(pagina.getTotalElements()).isEqualTo(12);
        assertThat(pagina.getTotalPages()).isEqualTo(3);
        assertThat(pagina.getNumber()).isEqualTo(2);
        assertThat(pagina.getContent())
                .extracting(Lancamento::getDescricao)
                .containsExactly("Item 11", "Item 12");
    }

    @Test
    @DisplayName("RF-06 / RN-06: totaisPorCategoriaETipo sem período deve agrupar por categoria e tipo")
    void deveAgruparTotaisPorCategoriaETipoSemPeriodo() {
        // Arrange
        repository.saveAndFlush(umaEntrada().comCategoria(Categoria.SALARIO).comValor("1000.00").build());
        repository.saveAndFlush(umaEntrada().comCategoria(Categoria.SALARIO).comValor("500.50").build());
        repository.saveAndFlush(umaSaida().comCategoria(Categoria.ALIMENTACAO).comValor("120.25").build());
        repository.saveAndFlush(umaEntrada().comCategoria(Categoria.ALIMENTACAO).comValor("30.00").build());

        // Act
        List<TotalPorCategoriaETipo> totais = repository.totaisPorCategoriaETipo(null, null);

        // Assert
        assertThat(totais).containsExactlyInAnyOrder(
                new TotalPorCategoriaETipo(Categoria.SALARIO, TipoLancamento.ENTRADA, new BigDecimal("1500.50")),
                new TotalPorCategoriaETipo(Categoria.ALIMENTACAO, TipoLancamento.SAIDA, new BigDecimal("120.25")),
                new TotalPorCategoriaETipo(Categoria.ALIMENTACAO, TipoLancamento.ENTRADA, new BigDecimal("30.00")));
    }

    @Test
    @DisplayName("RF-06 / RN-06: totaisPorCategoriaETipo com período deve incluir exatamente os extremos")
    void deveRespeitarExtremosInclusivosEmTotaisPorCategoriaETipoComPeriodo() {
        // Arrange
        LocalDate inicio = HOJE.minusDays(10);
        LocalDate fim = HOJE.minusDays(3);

        repository.saveAndFlush(umaEntrada().comCategoria(Categoria.VENDAS).comValor("999.00").comData(inicio.minusDays(1)).build());
        repository.saveAndFlush(umaEntrada().comCategoria(Categoria.VENDAS).comValor("100.00").comData(inicio).build());
        repository.saveAndFlush(umaEntrada().comCategoria(Categoria.VENDAS).comValor("250.00").comData(fim).build());
        repository.saveAndFlush(umaEntrada().comCategoria(Categoria.VENDAS).comValor("888.00").comData(fim.plusDays(1)).build());

        // Act
        List<TotalPorCategoriaETipo> totais = repository.totaisPorCategoriaETipo(inicio, fim);

        // Assert
        assertThat(totais).containsExactly(
                new TotalPorCategoriaETipo(Categoria.VENDAS, TipoLancamento.ENTRADA, new BigDecimal("350.00")));
    }

    @Test
    @DisplayName("RF-06 / RN-06: totaisPorCategoriaETipo deve retornar lista vazia quando tabela estiver vazia")
    void deveRetornarListaVaziaEmTotaisPorCategoriaETipo_quandoTabelaVazia() {
        // Act
        List<TotalPorCategoriaETipo> totais = repository.totaisPorCategoriaETipo(HOJE.minusDays(5), HOJE);

        // Assert
        assertThat(totais).isEmpty();
    }
}
