package br.edu.ads.fluxocaixa.support;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import org.springframework.test.util.ReflectionTestUtils;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.Lancamento;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;
import br.edu.ads.fluxocaixa.dto.LancamentoRequest;

/** Object mother: lançamentos e requisições válidos para os testes, sem dados copiados e colados. */
public final class LancamentoMother {

    public static final Instant CRIADO_EM = Instant.parse("2026-12-01T12:00:00Z");

    private LancamentoMother() {
    }

    public static Lancamento lancamento(TipoLancamento tipo, String valor, LocalDate data) {
        return lancamento("Lançamento de teste", tipo, Categoria.OUTROS, valor, data);
    }

    public static Lancamento lancamento(String descricao, TipoLancamento tipo, Categoria categoria,
                                        String valor, LocalDate data) {
        return new Lancamento(descricao, new BigDecimal(valor), tipo, categoria, data, CRIADO_EM);
    }

    /** Define o id que o banco geraria, para testes que não passam pela persistência. */
    public static Lancamento comId(Lancamento lancamento, Long id) {
        ReflectionTestUtils.setField(lancamento, "id", id);
        return lancamento;
    }

    public static LancamentoRequest request(TipoLancamento tipo, String valor, LocalDate data) {
        return request("Lançamento de teste", tipo, Categoria.OUTROS, valor, data);
    }

    public static LancamentoRequest request(String descricao, TipoLancamento tipo, Categoria categoria,
                                            String valor, LocalDate data) {
        return new LancamentoRequest(descricao, new BigDecimal(valor), tipo, categoria, data);
    }
}
