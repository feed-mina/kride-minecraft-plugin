package dev.kride.minecraft.core;

import com.google.gson.JsonObject;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/**
 * KRIDE 서버를 HTTP 로 부른다. baseUrl 은 KRIDE 웹 주소(예: https://example.com)다.
 * 게임 서버 전용 주소에는 서버끼리만 아는 열쇠를 X-Kride-Game-Token 으로 붙인다. 열쇠는 기록(log)에 남기지 않는다.
 */
public final class HttpKrideBackend implements KrideBackend {
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
    private final String baseUrl;
    private final String token;

    public HttpKrideBackend(String baseUrl, String token) {
        String trimmed = baseUrl == null ? "" : baseUrl.strip();
        while (trimmed.endsWith("/")) trimmed = trimmed.substring(0, trimmed.length() - 1);
        if (!trimmed.matches("https?://[^\\s/]+(/[^\\s]*)?")) throw new IllegalArgumentException("api-base-url must be an http(s) address");
        this.baseUrl = trimmed;
        this.token = token == null ? "" : token.strip();
    }

    private HttpResponse<String> send(HttpRequest.Builder request) {
        try {
            return http.send(request.timeout(TIMEOUT).header("Accept", "application/json").build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new BackendException("KRIDE server did not answer", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BackendException("Interrupted", e);
        }
    }

    @Override
    public LinkResult link(String code, UUID player, String playerName) {
        JsonObject body = new JsonObject();
        body.addProperty("code", code);
        body.addProperty("playerUuid", player.toString());
        body.addProperty("playerName", playerName);
        HttpResponse<String> answer;
        try {
            answer = send(HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/game/minecraft/link"))
                    .header("Content-Type", "application/json").header("X-Kride-Game-Token", token)
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8)));
        } catch (BackendException e) {
            return LinkResult.FAILED;
        }
        return switch (answer.statusCode()) {
            case 200 -> LinkResult.LINKED;
            case 400, 404 -> LinkResult.WRONG_CODE;
            case 401, 403, 503 -> LinkResult.NOT_OPEN;
            default -> LinkResult.FAILED;
        };
    }

    @Override
    public Optional<PlayerBlocks> blocks(UUID player) {
        HttpResponse<String> answer = send(HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/game/minecraft/players/" + player + "/blocks"))
                .header("X-Kride-Game-Token", token).GET());
        if (answer.statusCode() == 404) return Optional.empty();
        if (answer.statusCode() != 200) throw new BackendException("KRIDE server answered " + answer.statusCode(), null);
        try {
            return Optional.of(KrideJson.playerBlocks(answer.body()));
        } catch (IllegalArgumentException e) {
            throw new BackendException("KRIDE server answer could not be read", e);
        }
    }

    @Override
    public Catalog catalog() {
        HttpResponse<String> answer = send(HttpRequest.newBuilder(URI.create(baseUrl + "/api/kride/minecraft/catalog")).GET());
        if (answer.statusCode() != 200) throw new BackendException("KRIDE catalog answered " + answer.statusCode(), null);
        try {
            return KrideJson.catalog(answer.body());
        } catch (IllegalArgumentException e) {
            throw new BackendException("KRIDE catalog could not be read", e);
        }
    }
}
