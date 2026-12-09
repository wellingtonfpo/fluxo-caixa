package br.edu.ads.fluxocaixa.util;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import org.springframework.test.util.ReflectionTestUtils;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.Lancamento;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;

public class LancamentoBuilder {
    private Long id;
    private String descricao = "Salário de dezembro";
    private BigDecimal valor = new BigDecimal("100.00");
    private TipoLancamento tipo = TipoLancamento.ENTRADA;
    private Categoria categoria = Categoria.SALARIO;
    private LocalDate data = LocalDate.of(2026, 12, 5);
    private Instant criadoEm = Instant.parse("2026-12-05T12:00:00Z");

    public static LancamentoBuilder umLancamentoSalvo() {
        return new LancamentoBuilder();
    }

    public LancamentoBuilder comId(Long id) {
        this.id = id;
        return this;
    }

    public LancamentoBuilder comDescricao(String descricao) {
        this.descricao = descricao;
        return this;
    }

    public LancamentoBuilder entrada(String valor) {
        this.tipo = TipoLancamento.ENTRADA;
        this.categoria = Categoria.SALARIO;
        this.valor = new BigDecimal(valor);
        return this;
    }

    public LancamentoBuilder saida(String valor) {
        this.tipo = TipoLancamento.SAIDA;
        this.categoria = Categoria.MORADIA;
        this.valor = new BigDecimal(valor);
        return this;
    }

    public LancamentoBuilder naData(LocalDate data) {
        this.data = data;
        return this;
    }

    public LancamentoBuilder criadoEm(Instant criadoEm) {
        this.criadoEm = criadoEm;
        return this;
    }

    public Lancamento build() {
        Lancamento lancamento = new Lancamento(descricao, valor, tipo, categoria, data, criadoEm);
        if (id != null) {
            ReflectionTestUtils.setField(lancamento, "id", id);
        }
        return lancamento;
    }
}
