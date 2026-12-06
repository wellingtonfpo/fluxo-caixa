package br.edu.ads.fluxocaixa.config;

import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.edu.ads.fluxocaixa.repository.LancamentoRepository;

/**
 * Rota de apoio aos testes E2E. Só existe quando o perfil "e2e" está ativo
 * (mvn spring-boot:run -Dspring-boot.run.profiles=e2e).
 */
@RestController
@RequestMapping("/api/test")
@Profile("e2e")
public class TestSupportController {

    private final LancamentoRepository repository;

    public TestSupportController(LancamentoRepository repository) {
        this.repository = repository;
    }

    @PostMapping("/reset")
    public ResponseEntity<Void> reset() {
        repository.deleteAllInBatch();
        return ResponseEntity.noContent().build();
    }
}
