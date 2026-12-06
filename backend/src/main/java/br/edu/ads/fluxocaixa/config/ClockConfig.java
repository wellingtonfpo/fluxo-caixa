package br.edu.ads.fluxocaixa.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Relógio da aplicação. Toda regra que depende de "hoje" (RN-03 e RN-05) usa este bean,
 * o que permite fixar o tempo nos testes (por exemplo com {@code Clock.fixed(...)}).
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock(@Value("${app.timezone:America/Sao_Paulo}") String timezone) {
        return Clock.system(ZoneId.of(timezone));
    }
}
