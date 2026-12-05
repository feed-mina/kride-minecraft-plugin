package dev.kride.minecraft.core;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 이 컴퓨터에 작은 서버를 띄워 실제로 HTTP 를 주고받아 본다. */
class HttpKrideBackendTest {
    private static final UUID PLAYER = UUID.fromString("069a79f4-44e9-4726-a5be-fca90e38aaf5");
    private HttpServer server;
    private String base;
    private final List<String> seen = new ArrayList<>();
    private int status = 200;
    private String answer = "{}";

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            seen.add(exchange.getRequestMethod() + " " + exchange.getRequestURI() + " token=" + exchange.getRequestHeaders().getFirst("X-Kride-Game-Token") + " " + body);
            byte[] bytes = answer.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stop() { server.stop(0); }

    @Test
    void 코드와_게임_계정을_열쇠와_함께_보낸다() {
        KrideBackend backend = new HttpKrideBackend(base + "/", " secret ");

        assertEquals(KrideBackend.LinkResult.LINKED, backend.link("ABCD2345", PLAYER, "Steve"));
        assertEquals(List.of("POST /api/v1/game/minecraft/link token=secret "
                + "{\"code\":\"ABCD2345\",\"playerUuid\":\"069a79f4-44e9-4726-a5be-fca90e38aaf5\",\"playerName\":\"Steve\"}"), seen);
    }

    @Test
    void 서버의_답에_따라_결과를_나눈다() {
        KrideBackend backend = new HttpKrideBackend(base, "secret");
        int[] codes = { 404, 400, 401, 503, 500 };
        KrideBackend.LinkResult[] expected = { KrideBackend.LinkResult.WRONG_CODE, KrideBackend.LinkResult.WRONG_CODE,
                KrideBackend.LinkResult.NOT_OPEN, KrideBackend.LinkResult.NOT_OPEN, KrideBackend.LinkResult.FAILED };
        for (int i = 0; i < codes.length; i++) {
            status = codes[i];
            assertEquals(expected[i], backend.link("ABCD2345", PLAYER, "Steve"), "status " + codes[i]);
        }
        server.stop(0);
        assertEquals(KrideBackend.LinkResult.FAILED, backend.link("ABCD2345", PLAYER, "Steve"));
    }

    @Test
    void 이어진_플레이어의_블록을_받고_이어지지_않았으면_비어_있다() {
        KrideBackend backend = new HttpKrideBackend(base, "secret");
        answer = Fixtures.BLOCKS;
        assertEquals(3, backend.blocks(PLAYER).orElseThrow().souvenirs().size());
        assertEquals("GET /api/v1/game/minecraft/players/" + PLAYER + "/blocks token=secret ", seen.get(0));

        status = 404;
        assertTrue(backend.blocks(PLAYER).isEmpty());
        status = 500;
        assertThrows(KrideBackend.BackendException.class, () -> backend.blocks(PLAYER));
        status = 200;
        answer = "<html>";
        assertThrows(KrideBackend.BackendException.class, () -> backend.blocks(PLAYER));
    }

    @Test
    void 공개_자료는_열쇠_없이_받는다() {
        answer = Fixtures.CATALOG;
        Catalog catalog = new HttpKrideBackend(base, "secret").catalog();
        assertEquals(1, catalog.shapes().size());
        assertEquals("GET /api/kride/minecraft/catalog token=null ", seen.get(0));
    }

    @Test
    void 주소_모양이_아니면_만들지_않는다() {
        assertThrows(IllegalArgumentException.class, () -> new HttpKrideBackend("example.com", "secret"));
        assertThrows(IllegalArgumentException.class, () -> new HttpKrideBackend("", "secret"));
    }
}
