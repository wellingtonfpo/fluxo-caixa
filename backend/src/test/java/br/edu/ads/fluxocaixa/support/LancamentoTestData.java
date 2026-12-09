package br.edu.ads.fluxocaixa.support;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.Lancamento;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;
import br.edu.ads.fluxocaixa.dto.LancamentoRequest;

/** Object Mothers e builders reutilizáveis para os testes do back-end. */
public final class LancamentoTestData {

    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    public static final Instant INSTANTE_FIXO = Instant.parse("2026-12-06T15:00:00Z");
    public static final Clock CLOCK_FIXO = Clock.fixed(INSTANTE_FIXO, FUSO);
    public static final LocalDate HOJE = LocalDate.now(CLOCK_FIXO);

    private LancamentoTestData() {
    }

    public static RequestBuilder umaEntradaRequest() {
        return new RequestBuilder()
                .comDescricao("Salário mensal")
                .comValor(new BigDecimal("3500.00"))
                .comTipo(TipoLancamento.ENTRADA)
                .comCategoria(Categoria.SALARIO)
                .comData(HOJE);
    }

    public static RequestBuilder umaSaidaRequest() {
        return new RequestBuilder()
                .comDescricao("Aluguel")
                .comValor(new BigDecimal("1200.00"))
                .comTipo(TipoLancamento.SAIDA)
                .comCategoria(Categoria.MORADIA)
                .comData(HOJE);
    }

    public static LancamentoBuilder umaEntrada() {
        return new LancamentoBuilder()
                .comDescricao("Salário mensal")
                .comValor(new BigDecimal("3500.00"))
                .comTipo(TipoLancamento.ENTRADA)
                .comCategoria(Categoria.SALARIO)
                .comData(HOJE)
                .comCriadoEm(INSTANTE_FIXO);
    }

    public static LancamentoBuilder umaSaida() {
        return new LancamentoBuilder()
                .comDescricao("Aluguel")
                .comValor(new BigDecimal("1200.00"))
                .comTipo(TipoLancamento.SAIDA)
                .comCategoria(Categoria.MORADIA)
                .comData(HOJE)
                .comCriadoEm(INSTANTE_FIXO);
    }

    public static final class RequestBuilder {
        private String descricao;
        private BigDecimal valor;
        private TipoLancamento tipo;
        private Categoria categoria;
        private LocalDate data;

        private RequestBuilder() {
        }

        public RequestBuilder comDescricao(String descricao) {
            this.descricao = descricao;
            return this;
        }

        public RequestBuilder comValor(BigDecimal valor) {
            this.valor = valor;
            return this;
        }

        public RequestBuilder comValor(String valor) {
            this.valor = new BigDecimal(valor);
            return this;
        }

        public RequestBuilder comTipo(TipoLancamento tipo) {
            this.tipo = tipo;
            return this;
        }

        public RequestBuilder comCategoria(Categoria categoria) {
            this.categoria = categoria;
            return this;
        }

        public RequestBuilder comData(LocalDate data) {
            this.data = data;
            return this;
        }

        public LancamentoRequest build() {
            return new LancamentoRequest(descricao, valor, tipo, categoria, data);
        }
    }

    public static final class LancamentoBuilder {
        private String descricao;
        private BigDecimal valor;
        private TipoLancamento tipo;
        private Categoria categoria;
        private LocalDate data;
        private Instant criadoEm;

        private LancamentoBuilder() {
        }

        public LancamentoBuilder comDescricao(String descricao) {
            this.descricao = descricao;
            return this;
        }

        public LancamentoBuilder comValor(BigDecimal valor) {
            this.valor = valor;
            return this;
        }

        public LancamentoBuilder comValor(String valor) {
            this.valor = new BigDecimal(valor);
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

        public LancamentoBuilder comCriadoEm(Instant criadoEm) {
            this.criadoEm = criadoEm;
            return this;
        }

        public Lancamento build() {
            return new Lancamento(descricao, valor, tipo, categoria, data, criadoEm);
        }
    }
}
