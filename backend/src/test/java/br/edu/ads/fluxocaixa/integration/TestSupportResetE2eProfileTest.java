package br.edu.ads.fluxocaixa.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import br.edu.ads.fluxocaixa.domain.TipoLancamento;
import br.edu.ads.fluxocaixa.repository.LancamentoRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("e2e")
class TestSupportResetE2eProfileTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private LancamentoRepository repository;

    @Test
    void resetDeveRetornar204EZerarBase() throws Exception {
        String json = """
                {"descricao":"Teste","valor":10,"tipo":"ENTRADA","categoria":"SALARIO","data":"2026-12-06"}
                """;
        mvc.perform(post("/api/lancamentos").contentType("application/json").content(json))
                .andExpect(status().isCreated());
        assertThat(repository.count()).isEqualTo(1);

        mvc.perform(post("/api/test/reset"))
                .andExpect(status().isNoContent());

        assertThat(repository.count()).isZero();
        assertThat(repository.somaBrutaPorTipo(TipoLancamento.ENTRADA)).isNull();
        assertThat(repository.findAll()).isEmpty();
    }
}
