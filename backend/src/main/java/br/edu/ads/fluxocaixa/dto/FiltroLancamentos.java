package br.edu.ads.fluxocaixa.dto;

import java.time.LocalDate;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;

/** Filtros opcionais da listagem; qualquer campo pode ser nulo. */
public record FiltroLancamentos(TipoLancamento tipo, Categoria categoria,
                                LocalDate dataInicio, LocalDate dataFim) {

    public static FiltroLancamentos vazio() {
        return new FiltroLancamentos(null, null, null, null);
    }
}
