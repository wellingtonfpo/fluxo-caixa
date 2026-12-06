package br.edu.ads.fluxocaixa.dto;

import java.math.BigDecimal;
import java.util.List;

import br.edu.ads.fluxocaixa.domain.Categoria;

public record ResumoResponse(
        BigDecimal totalEntradas,
        BigDecimal totalSaidas,
        BigDecimal saldo,
        List<TotalCategoria> porCategoria) {

    public record TotalCategoria(Categoria categoria, BigDecimal totalEntradas, BigDecimal totalSaidas) {
    }
}
