package br.edu.ads.fluxocaixa.repository;

import java.math.BigDecimal;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;

public record TotalPorCategoriaETipo(Categoria categoria, TipoLancamento tipo, BigDecimal total) {
}
