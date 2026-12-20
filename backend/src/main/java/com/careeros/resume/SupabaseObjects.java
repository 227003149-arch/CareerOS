package com.careeros.resume;

import java.io.*;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.concurrent.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@Profile("cloud")
final class SupabaseObjects {
    private static final String BUCKET="careeros-resumes";
    private final HttpClient http=HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY)
        .followRedirects(HttpClient.Redirect.NEVER).connectTimeout(Duration.ofSeconds(4)).build();
    private final String base;
    private final String key;
    private final ObjectMapper json = new ObjectMapper();

    @org.springframework.beans.factory.annotation.Autowired
    SupabaseObjects(@Value("${SUPABASE_PROJECT_REF:}") String ref,
                    @Value("${SUPABASE_SECRET_KEY:}") String secret) {
        if (!ref.matches("[a-z]{20}") || !secret.matches("sb_secret_[A-Za-z0-9_-]{20,}"))
            throw new IllegalStateException("Private storage configuration is invalid.");
        base="https://"+ref+".supabase.co/storage/v1/";
        key=secret;
    }

    // The test transport can only target the in-process loopback fixture.
    SupabaseObjects(int port) {
        base="http://127.0.0.1:"+port+"/storage/v1/";
        key=UUID.randomUUID().toString();
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create(base+path)).timeout(Duration.ofSeconds(12))
            .header("apikey",key).header("Cache-Control","no-store");
    }

    private <T> HttpResponse<T> send(HttpRequest.Builder request,HttpResponse.BodyHandler<T> body) {
        try {
            return http.send(request.build(),body);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw PrivateFiles.unavailable();
        } catch (IOException e) { throw PrivateFiles.unavailable(); }
    }

    // Enforce the cap on the wire even for chunked responses, under the request deadline.
    static final class Limited implements HttpResponse.BodySubscriber<byte[]> {
        private final CompletableFuture<byte[]> body=new CompletableFuture<>();
        private final ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        private final int limit;
        private Flow.Subscription stream;

        Limited(int limit) { this.limit=limit; }
        public CompletionStage<byte[]> getBody() { return body; }
        public void onSubscribe(Flow.Subscription subscription) {
            stream=subscription;
            stream.request(1);
        }
        public void onNext(List<ByteBuffer> buffers) {
            for (var buffer:buffers) {
                if (buffer.remaining()>limit-bytes.size()) {
                    stream.cancel();
                    body.complete(null);
                    return;
                }
                var block=new byte[buffer.remaining()];
                buffer.get(block);
                bytes.writeBytes(block);
            }
            stream.request(1);
        }
        public void onError(Throwable error) { body.completeExceptionally(error); }
        public void onComplete() { body.complete(bytes.size()==0 ? null : bytes.toByteArray()); }
    }

    private byte[] get(String path,int limit) {
        var response=send(request(path).GET(),info -> {
            return new Limited(info.statusCode()==200 ? limit : 0);
        });
        if (response.body()==null) throw PrivateFiles.unavailable();
        return response.body();
    }

    void checkBucket() {
        try {
            var bucket=json.readTree(get("bucket/"+BUCKET,16384));
            var types=bucket.path("allowed_mime_types");
            if (!BUCKET.equals(bucket.path("id").asString()) || !bucket.path("public").isBoolean() ||
                bucket.path("public").asBoolean() || bucket.path("file_size_limit").asLong()!=ResumeService.MAX_BYTES ||
                !types.isArray() || types.size()!=1 || !"application/pdf".equals(types.get(0).asString()))
                throw PrivateFiles.unavailable();
        } catch (RuntimeException e) { throw PrivateFiles.unavailable(); }
    }

    void write(UUID id,byte[] data) {
        checkBucket();
        var response=send(request("object/"+BUCKET+"/"+id+".pdf")
            .header("Content-Type","application/pdf").header("x-upsert","false")
            .POST(HttpRequest.BodyPublishers.ofByteArray(data)),HttpResponse.BodyHandlers.discarding());
        if (response.statusCode()!=200 && response.statusCode()!=201) throw PrivateFiles.unavailable();
    }

    byte[] read(UUID id) {
        return get("object/authenticated/"+BUCKET+"/"+id+".pdf",ResumeService.MAX_BYTES);
    }

    boolean remove(UUID id) {
        try {
            var response=send(request("object/"+BUCKET+"/"+id+".pdf").DELETE(),HttpResponse.BodyHandlers.discarding());
            return response.statusCode()==200 || response.statusCode()==204;
        } catch (org.springframework.web.server.ResponseStatusException ignored) { return false; }
    }
}
