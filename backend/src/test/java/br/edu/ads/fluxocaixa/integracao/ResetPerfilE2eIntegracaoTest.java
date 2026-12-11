package br.edu.ads.fluxocaixa.integracao;

import static br.edu.ads.fluxocaixa.support.LancamentoBuilder.umLancamento;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import br.edu.ads.fluxocaixa.repository.LancamentoRepository;
import br.edu.ads.fluxocaixa.support.RelogioFixo;

/** T4 – no perfil "e2e" a rota de apoio POST /api/test/reset existe e apaga tudo. Banco separado do outro contexto. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:fluxocaixa-e2e;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("e2e")
class ResetPerfilE2eIntegracaoTest {

    @TestConfiguration
    static class RelogioDeTeste {
        @Bean
        @Primary
        Clock relogioFixo() {
            return RelogioFixo.clock();
        }
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private LancamentoRepository repositorio;

    @Test
    @DisplayName("Perfil e2e: POST /api/test/reset responde 204 e apaga todos os lançamentos")
    void deveApagarTudo_quandoResetNoPerfilE2e() throws Exception {
        mvc.perform(post("/api/lancamentos").contentType(MediaType.APPLICATION_JSON).content(umLancamento().buildJson()))
                .andExpect(status().isCreated());
        assertThat(repositorio.count()).isEqualTo(1);

        mvc.perform(post("/api/test/reset")).andExpect(status().isNoContent());

        mvc.perform(get("/api/lancamentos")).andExpect(jsonPath("$.totalElementos").value(0));
    }
}
