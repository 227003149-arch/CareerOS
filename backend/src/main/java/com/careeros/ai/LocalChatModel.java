package com.careeros.ai;

import com.fasterxml.jackson.databind.*;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.*;
import org.springframework.ai.chat.prompt.Prompt;

/** Explicitly enabled loopback transport. No proxy, redirects, cloud endpoints or tools. */
final class LocalChatModel implements ChatModel {
    private final HttpClient http=HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY)
        .connectTimeout(Duration.ofSeconds(2)).version(HttpClient.Version.HTTP_1_1).build();
    private final ObjectMapper json=new ObjectMapper();
    private final String key;

    LocalChatModel(String key) { this.key=key; }

    public ChatResponse call(Prompt prompt) {
        var messages=prompt.getInstructions().stream().map(m->
            Map.of("role",m.getMessageType().getValue(),"content",m.getText())).toList();
        var schema=Map.of("type","object","properties",Map.of("summary",Map.of("type","string")),
                          "required",List.of("summary"),"additionalProperties",false);
        var payload=Map.of("messages",messages,"temperature",0,"max_tokens",160,"stream",false,
            "response_format",Map.of("type","json_object","schema",schema));
        try {
            var request=HttpRequest.newBuilder(URI.create("http://127.0.0.1:18091/v1/chat/completions"))
                .header("Content-Type","application/json").header("Authorization","Bearer "+key)
                .timeout(Duration.ofSeconds(55)).POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(payload))).build();
            var result=http.send(request,HttpResponse.BodyHandlers.ofInputStream());
            try (var body=result.body()) {
                if (result.statusCode()==429) throw new ModelProvider.Limited();
                if (result.statusCode()!=200) throw new IllegalStateException("Local model unavailable.");
                var choice=json.readTree(body.readNBytes(16384)).at("/choices/0");
                if (!choice.path("finish_reason").asText().equals("stop")) throw new ModelProvider.Invalid();
                var message=new AssistantMessage(choice.at("/message/content").asText());
                return new ChatResponse(List.of(new Generation(message)));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Local model interrupted.");
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Local model unavailable.");
        }
    }
}
