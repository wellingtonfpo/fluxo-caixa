package br.edu.ads.fluxocaixa.support;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import org.springframework.test.util.ReflectionTestUtils;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.Lancamento;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;
import br.edu.ads.fluxocaixa.dto.LancamentoRequest;

/**
 * Test Data Builder: cria lançamentos (entidade) e corpos de requisição com valores padrão válidos.
 * Cada teste altera só o que importa para ele.
 */
public final class LancamentoBuilder {

    private Long id;
    private String descricao = "Salário de dezembro";
    private BigDecimal valor = new BigDecimal("100.00");
    private TipoLancamento tipo = TipoLancamento.ENTRADA;
    private Categoria categoria = Categoria.SALARIO;
    private LocalDate data = RelogioFixo.HOJE;
    private Instant criadoEm = RelogioFixo.INSTANTE;

    private LancamentoBuilder() {
    }

    public static LancamentoBuilder umLancamento() {
        return new LancamentoBuilder();
    }

    public static LancamentoBuilder umaEntrada(String valor) {
        return new LancamentoBuilder().comTipo(TipoLancamento.ENTRADA).comCategoria(Categoria.SALARIO).comValor(valor);
    }

    public static LancamentoBuilder umaSaida(String valor) {
        return new LancamentoBuilder().comTipo(TipoLancamento.SAIDA).comCategoria(Categoria.MORADIA)
                .comDescricao("Aluguel").comValor(valor);
    }

    public LancamentoBuilder comId(long id) {
        this.id = id;
        return this;
    }

    public LancamentoBuilder comDescricao(String descricao) {
        this.descricao = descricao;
        return this;
    }

    public LancamentoBuilder comValor(String valor) {
        this.valor = valor == null ? null : new BigDecimal(valor);
        return this;
    }

    public LancamentoBuilder comTipo(TipoLancamento tipo) {
        this.tipo = tipo;
        return this;
    }

    public LancamentoBuilder comCategoria(Categoria categoria) {
        this.categoria = categoria;
        return this;
    }

    public LancamentoBuilder comData(LocalDate data) {
        this.data = data;
        return this;
    }

    public LancamentoBuilder diasAtras(long dias) {
        this.data = RelogioFixo.HOJE.minusDays(dias);
        return this;
    }

    /** Entidade; o id (gerado pelo banco em produção) é preenchido por reflexão quando informado. */
    public Lancamento build() {
        Lancamento l = new Lancamento(descricao, valor, tipo, categoria, data, criadoEm);
        if (id != null) {
            ReflectionTestUtils.setField(l, "id", id);
        }
        return l;
    }

    /** Corpo de POST/PUT com os mesmos dados. */
    public LancamentoRequest buildRequest() {
        return new LancamentoRequest(descricao, valor, tipo, categoria, data);
    }

    /** Corpo de POST/PUT em JSON, para MockMvc. */
    public String buildJson() {
        return """
                {"descricao":%s,"valor":%s,"tipo":%s,"categoria":%s,"data":%s}"""
                .formatted(
                        descricao == null ? "null" : "\"" + descricao + "\"",
                        valor == null ? "null" : valor.toPlainString(),
                        tipo == null ? "null" : "\"" + tipo + "\"",
                        categoria == null ? "null" : "\"" + categoria + "\"",
                        data == null ? "null" : "\"" + data + "\"");
    }
}
