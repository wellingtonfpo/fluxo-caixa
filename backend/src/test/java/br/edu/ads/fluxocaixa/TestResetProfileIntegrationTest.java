package br.edu.ads.fluxocaixa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.Lancamento;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;
import br.edu.ads.fluxocaixa.repository.LancamentoRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("e2e")
class TestResetProfileIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired LancamentoRepository repository;

    @Test void resetNoPerfilE2eLimpaBancoERetorna204() throws Exception {
        repository.saveAndFlush(new Lancamento("Teste", new BigDecimal("1.00"), TipoLancamento.ENTRADA,
                Categoria.OUTROS, LocalDate.of(2026, 12, 1), Instant.parse("2026-12-01T12:00:00Z")));
        mvc.perform(post("/api/test/reset")).andExpect(status().isNoContent());
        assertThat(repository.count()).isZero();
    }
}
