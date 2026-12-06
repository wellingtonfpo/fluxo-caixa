package br.edu.ads.fluxocaixa.e2e;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Cliente HTTP mínimo para preparar o cenário dos testes E2E sem passar pela interface
 * (mais rápido e mais estável do que cadastrar tudo pela tela).
 */
public final class ApiE2E {

    private static final HttpClient CLIENTE = HttpClient.newHttpClient();
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private ApiE2E() {
    }

    /** Apaga todos os lançamentos. Só funciona com o back-end no perfil "e2e". */
    public static void reset() {
        HttpResponse<String> resposta = enviar(HttpRequest.newBuilder(URI.create(BaseE2ETest.URL_API + "/api/test/reset"))
                .POST(HttpRequest.BodyPublishers.noBody()));
        if (resposta.statusCode() != 204) {
            throw new IllegalStateException("Falha ao zerar a base (status " + resposta.statusCode()
                    + "). O back-end está rodando com o perfil e2e?");
        }
    }

    /**
     * Cria um lançamento pela API e devolve o corpo da resposta (JSON).
     *
     * @param valor texto com ponto decimal, por exemplo "100.00"
     * @param tipo ENTRADA ou SAIDA
     * @param categoria um dos valores do enum Categoria, por exemplo "SALARIO"
     */
    public static String criarLancamento(String descricao, String valor, String tipo, String categoria, LocalDate data) {
        String json = """
                {"descricao":"%s","valor":%s,"tipo":"%s","categoria":"%s","data":"%s"}"""
                .formatted(descricao.replace("\"", "\\\""), valor, tipo, categoria, data);
        HttpResponse<String> resposta = enviar(HttpRequest.newBuilder(URI.create(BaseE2ETest.URL_API + "/api/lancamentos"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)));
        if (resposta.statusCode() != 201) {
            throw new IllegalStateException("Falha ao criar lançamento (status " + resposta.statusCode() + "): " + resposta.body());
        }
        return resposta.body();
    }

    /** O "hoje" da aplicação (fuso America/Sao_Paulo). Use para calcular datas relativas. */
    public static LocalDate hoje() {
        return LocalDate.now(FUSO);
    }

    private static HttpResponse<String> enviar(HttpRequest.Builder requisicao) {
        try {
            return CLIENTE.send(requisicao.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível falar com a API em " + BaseE2ETest.URL_API, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
