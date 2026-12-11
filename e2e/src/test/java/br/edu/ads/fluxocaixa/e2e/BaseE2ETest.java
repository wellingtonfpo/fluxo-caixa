package br.edu.ads.fluxocaixa.e2e;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.extension.TestWatcher;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * Infraestrutura pronta para os testes E2E. Estenda esta classe nos seus testes.
 *
 * <p>O que ela faz por você:
 * <ul>
 *   <li>abre um Chrome (sem janela, a menos que você passe {@code -De2e.headless=false});</li>
 *   <li>antes de cada teste, apaga todos os lançamentos ({@code POST /api/test/reset}) e abre a aplicação;</li>
 *   <li>tira uma captura de tela em {@code target/screenshots} quando um teste falha.</li>
 * </ul>
 *
 * <p>Pré-requisitos: back-end rodando com o perfil {@code e2e} (porta 8080) e front-end no ar (porta 5173).
 * Veja o README da raiz do projeto.
 */
public abstract class BaseE2ETest {

    protected static final String URL_FRONT = System.getProperty("e2e.frontUrl", "http://localhost:5173");
    protected static final String URL_API = System.getProperty("e2e.apiUrl", "http://localhost:8080");
    protected static final Duration TEMPO_MAXIMO = Duration.ofSeconds(5);

    protected static WebDriver driver;

    @RegisterExtension
    static final TestWatcher CAPTURA_EM_FALHA = new TestWatcher() {
        @Override
        public void testFailed(ExtensionContext contexto, Throwable causa) {
            capturarTela(contexto.getRequiredTestClass().getSimpleName() + "-" + contexto.getRequiredTestMethod().getName());
        }
    };

    @BeforeAll
    static void abrirNavegador() {
        ChromeOptions opcoes = new ChromeOptions();
        if (!"false".equalsIgnoreCase(System.getProperty("e2e.headless", "true"))) {
            opcoes.addArguments("--headless=new");
        }
        opcoes.addArguments("--window-size=1366,900", "--lang=pt-BR", "--no-sandbox", "--disable-dev-shm-usage");
        driver = new ChromeDriver(opcoes);
    }

    @AfterAll
    static void fecharNavegador() {
        if (driver != null) {
            driver.quit();
            driver = null;
        }
    }

    @BeforeEach
    void prepararCenario() {
        ApiE2E.reset();
        driver.get(URL_FRONT);
    }

    /** Espera explícita: use no lugar de Thread.sleep. */
    protected static WebDriverWait esperar() {
        return new WebDriverWait(driver, TEMPO_MAXIMO);
    }

    /**
     * Preenche um campo {@code <input type="date">} no formato yyyy-MM-dd.
     * Digitar com sendKeys depende do idioma do navegador; este método não depende e dispara
     * o evento que o React escuta.
     */
    protected static void preencherData(WebElement campo, String dataIso) {
        ((JavascriptExecutor) driver).executeScript(
                "const el = arguments[0];"
                        + "Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set.call(el, arguments[1]);"
                        + "el.dispatchEvent(new Event('input', { bubbles: true }));",
                campo, dataIso);
    }

    protected static void capturarTela(String nome) {
        if (driver == null) {
            return;
        }
        try {
            byte[] png = ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);
            Path pasta = Path.of("target", "screenshots");
            Files.createDirectories(pasta);
            Files.write(pasta.resolve(nome + ".png"), png);
        } catch (IOException | RuntimeException e) {
            System.err.println("Não foi possível salvar a captura de tela: " + e.getMessage());
        }
    }
}
