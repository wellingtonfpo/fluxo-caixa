package br.edu.ads.fluxocaixa;

import static br.edu.ads.fluxocaixa.support.LancamentoMother.lancamento;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import br.edu.ads.fluxocaixa.domain.TipoLancamento;
import br.edu.ads.fluxocaixa.repository.LancamentoRepository;

/** T4: no perfil e2e, POST /api/test/reset responde 204 e apaga todos os lançamentos. */
/* Banco próprio para não compartilhar o H2 em memória com os contextos dos outros testes. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:reset-e2e;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("e2e")
class ResetPerfilE2eTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private LancamentoRepository repositorio;

    @Test
    @DisplayName("Apoio E2E: /api/test/reset responde 204 no perfil e2e e apaga os lançamentos")
    void deveApagarLancamentos_noResetDoPerfilE2e() throws Exception {
        repositorio.save(lancamento(TipoLancamento.ENTRADA, "10.00", LocalDate.of(2026, 12, 5)));
        repositorio.save(lancamento(TipoLancamento.SAIDA, "5.00", LocalDate.of(2026, 12, 5)));

        mvc.perform(post("/api/test/reset")).andExpect(status().isNoContent());

        assertThat(repositorio.count()).isZero();
    }
}
