package br.edu.ads.fluxocaixa.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.Lancamento;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;

public record LancamentoResponse(
        Long id,
        String descricao,
        BigDecimal valor,
        TipoLancamento tipo,
        Categoria categoria,
        LocalDate data,
        Instant criadoEm) {

    public static LancamentoResponse de(Lancamento l) {
        return new LancamentoResponse(l.getId(), l.getDescricao(), l.getValor(), l.getTipo(),
                l.getCategoria(), l.getData(), l.getCriadoEm());
    }
}
