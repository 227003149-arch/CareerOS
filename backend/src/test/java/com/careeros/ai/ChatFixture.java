package com.careeros.ai;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import tools.jackson.databind.ObjectMapper;

/** Controlled loopback responses for CI. Never packaged with the API. */
final class ChatFixture implements AutoCloseable {
    final String key = UUID.randomUUID().toString();
    final AtomicInteger calls = new AtomicInteger();
    private final HttpServer server;

    ChatFixture() throws IOException {
        var mapper = new ObjectMapper();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 18091), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            try (exchange) {
                if (!"POST".equals(exchange.getRequestMethod()) ||
                    !("Bearer " + key).equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
                    exchange.sendResponseHeaders(403, -1);
                    return;
                }
                var body = mapper.readTree(exchange.getRequestBody().readNBytes(65536));
                if (!body.at("/messages/0/role").asString().equals("system") ||
                    !body.at("/messages/1/role").asString().equals("user") ||
                    !body.at("/response_format/type").asString().equals("json_object")) {
                    exchange.sendResponseHeaders(400, -1);
                    return;
                }
                // Quote the synthetic PDF verbatim for the grounded assistant.
                String summary = body.at("/messages/0/content").asString().contains("continuous quote")
                    ? "Synthetic career profile" : "Practice a specific example and explain how you checked the outcome.";
                var message = mapper.createObjectNode().put("summary", summary);
                var response = mapper.createObjectNode();
                response.putArray("choices").addObject().put("finish_reason", "stop")
                    .putObject("message").put("content", message.toString());
                var bytes = response.toString().getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
                calls.incrementAndGet();
            }
        });
        server.start();
    }

    @Override public void close() { server.stop(0); }
}
