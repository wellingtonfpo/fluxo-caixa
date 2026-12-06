package br.edu.ads.fluxocaixa.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

@Entity
@Table(name = "lancamentos", indexes = @Index(name = "idx_lancamentos_data", columnList = "data"))
public class Lancamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String descricao;

    @Column(nullable = false, precision = 11, scale = 2)
    private BigDecimal valor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TipoLancamento tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Categoria categoria;

    @Column(nullable = false)
    private LocalDate data;

    @Column(nullable = false)
    private Instant criadoEm;

    protected Lancamento() {
        // exigido pelo JPA
    }

    public Lancamento(String descricao, BigDecimal valor, TipoLancamento tipo,
                      Categoria categoria, LocalDate data, Instant criadoEm) {
        this.descricao = descricao;
        this.valor = valor;
        this.tipo = tipo;
        this.categoria = categoria;
        this.data = data;
        this.criadoEm = criadoEm;
    }

    /** Altera os dados editáveis; id e criadoEm são preservados. */
    public void atualizar(String descricao, BigDecimal valor, TipoLancamento tipo,
                          Categoria categoria, LocalDate data) {
        this.descricao = descricao;
        this.valor = valor;
        this.tipo = tipo;
        this.categoria = categoria;
        this.data = data;
    }

    /** Quanto este lançamento soma (entrada) ou subtrai (saída) do saldo. */
    public BigDecimal efeitoNoSaldo() {
        return tipo == TipoLancamento.ENTRADA ? valor : valor.negate();
    }

    public Long getId() {
        return id;
    }

    public String getDescricao() {
        return descricao;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public TipoLancamento getTipo() {
        return tipo;
    }

    public Categoria getCategoria() {
        return categoria;
    }

    public LocalDate getData() {
        return data;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
