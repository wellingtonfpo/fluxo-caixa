package br.edu.ads.fluxocaixa.repository;

import java.time.LocalDate;

import org.springframework.data.jpa.domain.Specification;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.Lancamento;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;

/** Filtros combináveis da listagem. Parâmetros nulos são ignorados; datas são inclusivas. */
public final class LancamentoSpecs {

    private LancamentoSpecs() {
    }

    public static Specification<Lancamento> comFiltros(TipoLancamento tipo, Categoria categoria,
                                                       LocalDate dataInicio, LocalDate dataFim) {
        return (root, query, cb) -> {
            var predicado = cb.conjunction();
            if (tipo != null) {
                predicado = cb.and(predicado, cb.equal(root.get("tipo"), tipo));
            }
            if (categoria != null) {
                predicado = cb.and(predicado, cb.equal(root.get("categoria"), categoria));
            }
            if (dataInicio != null) {
                predicado = cb.and(predicado, cb.greaterThanOrEqualTo(root.get("data"), dataInicio));
            }
            if (dataFim != null) {
                predicado = cb.and(predicado, cb.lessThanOrEqualTo(root.get("data"), dataFim));
            }
            return predicado;
        };
    }
}
