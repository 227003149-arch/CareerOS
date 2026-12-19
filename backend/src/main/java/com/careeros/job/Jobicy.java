package com.careeros.job;

import tools.jackson.databind.*;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

/** One fixed anonymous feed. No redirects, user input, cookies or commercial key. */
@Component
class Jobicy {
    record Vacancy(long providerId,String company,String title,String location,String experience,
                   String url,String description,Instant expiry) {}
    static class Unavailable extends RuntimeException {
        final Instant retry;
        Unavailable(Instant retry) { this.retry=retry; }
    }
    private static final URI FEED=URI.create("https://jobicy.com/api/jobs?count=50");
    private final HttpClient client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4))
        .proxy(HttpClient.Builder.NO_PROXY).build();

    List<Vacancy> fetch() {
        var request=HttpRequest.newBuilder(FEED).timeout(Duration.ofSeconds(10))
            .header("Accept","application/json").GET().build();
        try {
            var response=client.send(request,HttpResponse.BodyHandlers.ofInputStream());
            try (var stream=response.body()) {
                if (response.statusCode()!=200)
                    throw new Unavailable(retry(response.headers().firstValue("Retry-After").orElse("")));
                var timeout=java.util.concurrent.CompletableFuture.delayedExecutor(10,java.util.concurrent.TimeUnit.SECONDS);
                timeout.execute(()->{try {stream.close();} catch(IOException ignored) {}});
                return parse(stream.readNBytes(4_000_001));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new Unavailable(null);
        } catch (IOException e) { throw new Unavailable(null); }
    }

    static Instant retry(String value) {
        try { return Instant.now().plusSeconds(Integer.toUnsignedLong(Integer.parseUnsignedInt(value))); }
        catch (NumberFormatException ignored) {
            try { return ZonedDateTime.parse(value,DateTimeFormatter.RFC_1123_DATE_TIME).toInstant(); }
            catch(DateTimeException e) { return null; }
        }
    }

    static List<Vacancy> parse(byte[] bytes) throws IOException {
        if (bytes.length>4_000_000) throw new IOException();
        JsonNode jobs;
        try { jobs=new ObjectMapper().readTree(bytes).path("jobs"); }
        catch (tools.jackson.core.JacksonException e) { throw new IOException("Invalid job feed."); }
        if (!jobs.isArray() || jobs.size()>50) throw new IOException();
        var rows=new ArrayList<Vacancy>();
        for (var j:jobs) {
            String url=j.path("url").asString("");
            long id=j.path("id").asLong(0);
            if (id<1 || !url.startsWith("https://jobicy.com/jobs/") || url.length()>2048) continue;
            try {
                URI.create(url);
                String company=text(j,"companyName",160),title=text(j,"jobTitle",180);
                if (company.isEmpty() || title.isEmpty()) continue;
                var expiry=j.hasNonNull("expiryDate")?Instant.parse(j.get("expiryDate").asString("")):null;
                if (expiry!=null && !expiry.isAfter(Instant.now())) continue;
                rows.add(new Vacancy(id,company,title,text(j,"jobGeo",160),text(j,"jobLevel",80),url,
                    text(j,"jobDescription",12000),expiry));
            } catch (IllegalArgumentException | DateTimeException ignored) { /* malformed listing */ }
        }
        if (!jobs.isEmpty() && rows.isEmpty()) throw new IOException();
        return rows;
    }

    private static String text(JsonNode node,String name,int max) {
        String value=HtmlUtils.htmlUnescape(node.path(name).asString("").replaceAll("<[^>]{0,512}>"," "))
            .replaceAll("[\\p{Cc}\\s]+"," ").strip();
        return value.length()>max ? value.substring(0,Character.isLowSurrogate(value.charAt(max))?max-1:max) : value;
    }
}
