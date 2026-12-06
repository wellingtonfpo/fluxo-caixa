package br.edu.ads.fluxocaixa.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.edu.ads.fluxocaixa.domain.Lancamento;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;

public interface LancamentoRepository extends JpaRepository<Lancamento, Long>, JpaSpecificationExecutor<Lancamento> {

    /** Soma bruta: o banco devolve null quando não há registros do tipo. Prefira {@link #somarPorTipo}. */
    @Query("select sum(l.valor) from Lancamento l where l.tipo = :tipo")
    BigDecimal somaBrutaPorTipo(@Param("tipo") TipoLancamento tipo);

    /** Soma de todos os lançamentos de um tipo; devolve zero (nunca null) quando não há registros. */
    default BigDecimal somarPorTipo(TipoLancamento tipo) {
        BigDecimal soma = somaBrutaPorTipo(tipo);
        return soma == null ? BigDecimal.ZERO : soma;
    }

    /** Totais agrupados por categoria e tipo, opcionalmente limitados a um período (extremos inclusivos). */
    @Query("""
            select new br.edu.ads.fluxocaixa.repository.TotalPorCategoriaETipo(l.categoria, l.tipo, sum(l.valor))
            from Lancamento l
            where (cast(:inicio as date) is null or l.data >= :inicio)
              and (cast(:fim as date) is null or l.data <= :fim)
            group by l.categoria, l.tipo
            """)
    List<TotalPorCategoriaETipo> totaisPorCategoriaETipo(@Param("inicio") LocalDate inicio,
                                                         @Param("fim") LocalDate fim);
}
