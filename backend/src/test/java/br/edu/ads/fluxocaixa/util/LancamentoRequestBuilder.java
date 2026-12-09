package br.edu.ads.fluxocaixa.util;

import java.math.BigDecimal;
import java.time.LocalDate;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;
import br.edu.ads.fluxocaixa.dto.LancamentoRequest;

public class LancamentoRequestBuilder {
    private String descricao = "Salário de dezembro";
    private BigDecimal valor = new BigDecimal("100.00");
    private TipoLancamento tipo = TipoLancamento.ENTRADA;
    private Categoria categoria = Categoria.SALARIO;
    private LocalDate data = LocalDate.of(2026, 12, 5);

    public static LancamentoRequestBuilder umLancamento() {
        return new LancamentoRequestBuilder();
    }

    public LancamentoRequestBuilder comDescricao(String descricao) {
        this.descricao = descricao;
        return this;
    }

    public LancamentoRequestBuilder comValor(String valor) {
        this.valor = valor == null ? null : new BigDecimal(valor);
        return this;
    }

    public LancamentoRequestBuilder comTipo(TipoLancamento tipo) {
        this.tipo = tipo;
        return this;
    }

    public LancamentoRequestBuilder comCategoria(Categoria categoria) {
        this.categoria = categoria;
        return this;
    }

    public LancamentoRequestBuilder entrada() {
        this.tipo = TipoLancamento.ENTRADA;
        this.categoria = Categoria.SALARIO;
        return this;
    }

    public LancamentoRequestBuilder saida() {
        this.tipo = TipoLancamento.SAIDA;
        this.categoria = Categoria.MORADIA;
        return this;
    }

    public LancamentoRequestBuilder naData(LocalDate data) {
        this.data = data;
        return this;
    }

    public LancamentoRequest build() {
        return new LancamentoRequest(descricao, valor, tipo, categoria, data);
    }
}
