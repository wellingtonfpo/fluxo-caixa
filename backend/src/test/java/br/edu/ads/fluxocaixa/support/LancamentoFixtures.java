package br.edu.ads.fluxocaixa.support;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.Lancamento;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;
import br.edu.ads.fluxocaixa.dto.LancamentoRequest;

public final class LancamentoFixtures {

    public static final LocalDate DATA = LocalDate.of(2026, 12, 8);
    public static final Instant CRIADO_EM = Instant.parse("2026-12-08T12:00:00Z");

    private LancamentoFixtures() {
    }

    public static LancamentoRequest requestValido() {
        return new LancamentoRequest("Salario mensal", new BigDecimal("10.25"),
                TipoLancamento.ENTRADA, Categoria.SALARIO, DATA);
    }

    public static Lancamento lancamento(TipoLancamento tipo) {
        return new Lancamento("Salario mensal", new BigDecimal("10.25"),
                tipo, Categoria.SALARIO, DATA, CRIADO_EM);
    }

    public static LancamentoRequest requestSaida(String valor, LocalDate data) {
        return new LancamentoRequest("Conta de luz", new BigDecimal(valor),
                TipoLancamento.SAIDA, Categoria.MORADIA, data);
    }

    public static Lancamento lancamentoComId(Long id) throws ReflectiveOperationException {
        Lancamento lancamento = lancamento(TipoLancamento.ENTRADA);
        // Representa uma entidade existente, sem depender do JPA ou de banco.
        var campoId = Lancamento.class.getDeclaredField("id");
        campoId.setAccessible(true);
        campoId.set(lancamento, id);
        return lancamento;
    }

    public static Lancamento lancamentoExistente(TipoLancamento tipo, String valor, LocalDate data)
            throws ReflectiveOperationException {
        var lancamento = new Lancamento("Salario mensal", new BigDecimal(valor), tipo,
                Categoria.SALARIO, data, Instant.parse("2026-11-01T12:00:00Z"));
        var campoId = Lancamento.class.getDeclaredField("id");
        campoId.setAccessible(true);
        campoId.set(lancamento, 7L);
        return lancamento;
    }

    public static LancamentoRequest requestEntrada(String valor, LocalDate data) {
        return new LancamentoRequest("Salario mensal", new BigDecimal(valor),
                TipoLancamento.ENTRADA, Categoria.SALARIO, data);
    }
}
