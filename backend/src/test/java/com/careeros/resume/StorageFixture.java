package com.careeros.resume;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

final class StorageFixture implements AutoCloseable {
    private final HttpServer server;
    final SupabaseObjects storage;
    final ConcurrentHashMap<String,byte[]> objects=new ConcurrentHashMap<>();
    final AtomicInteger requests=new AtomicInteger();
    volatile boolean publicBucket,failDelete,redirect;

    StorageFixture() throws IOException {
        server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        storage=new SupabaseObjects(server.getAddress().getPort());
        server.createContext("/storage/v1/",exchange->{
            try (exchange) {
                requests.incrementAndGet();
                String path=exchange.getRequestURI().getPath().substring("/storage/v1/".length());
                var headers=exchange.getRequestHeaders();
                if (headers.getFirst("apikey")==null || headers.getFirst("Authorization")!=null) {
                    exchange.sendResponseHeaders(401,-1);
                    return;
                }
                if (redirect) {
                    exchange.getResponseHeaders().add("Location","/denied");
                    exchange.sendResponseHeaders(307,-1);
                    return;
                }
                byte[] body=null;
                if (path.equals("bucket/careeros-resumes")) {
                    body=("""
                        {"id":"careeros-resumes","public":%s,"allowed_mime_types":["application/pdf"],"file_size_limit":2097152}
                        """).formatted(publicBucket).getBytes(StandardCharsets.UTF_8);
                } else if (path.matches("object/(authenticated/)?careeros-resumes/[0-9a-f-]{36}[.]pdf")) {
                    var name=path.substring(path.lastIndexOf('/')+1);
                    switch (exchange.getRequestMethod()) {
                        case "POST" -> {
                            if ("false".equals(headers.getFirst("x-upsert")) && "application/pdf".equals(headers.getFirst("Content-Type"))
                                && objects.putIfAbsent(name,exchange.getRequestBody().readAllBytes())==null) {
                                exchange.sendResponseHeaders(201,-1);
                                return;
                            }
                        }
                        case "GET" -> { if (path.startsWith("object/authenticated/")) body=objects.get(name); }
                        case "DELETE" -> {
                            if (!failDelete) objects.remove(name);
                            exchange.sendResponseHeaders(failDelete ? 500 : 204,-1);
                            return;
                        }
                    }
                }
                if (body==null) {
                    exchange.sendResponseHeaders(404,-1);
                } else {
                    exchange.sendResponseHeaders(200,0);
                    exchange.getResponseBody().write(body);
                }
            }
        });
        server.start();
    }
    public void close() { server.stop(0); }
}
