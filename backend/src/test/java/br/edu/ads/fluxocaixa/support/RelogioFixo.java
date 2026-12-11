package br.edu.ads.fluxocaixa.support;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** "Hoje" fixo para todos os testes do back-end: 10/12/2026, meio-dia em São Paulo. */
public final class RelogioFixo {

    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    public static final LocalDate HOJE = LocalDate.of(2026, 12, 10);
    public static final Instant INSTANTE = HOJE.atTime(12, 0).atZone(FUSO).toInstant();

    private RelogioFixo() {
    }

    public static Clock clock() {
        return Clock.fixed(INSTANTE, FUSO);
    }
}
