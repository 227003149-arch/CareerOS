package com.careeros.ai;

import java.util.*;
import java.util.regex.Pattern;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.*;

/** Deterministic, non-neural bag of words. No downloads, network or credentials. */
final class LocalEmbeddings implements EmbeddingModel {
    static final String MODEL="word-hash-512-v1";
    static final int WIDTH=512;
    private static final Pattern TERMS=Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N}+#]*");

    static List<String> words(String text) {
        return TERMS.matcher(text.toLowerCase(Locale.ROOT)).results().map(m->m.group()).toList();
    }

    @Override public int dimensions() { return WIDTH; }
    @Override public float[] embed(Document document) { return embed(document.getText()); }

    @Override public EmbeddingResponse call(EmbeddingRequest request) {
        var rows=new ArrayList<Embedding>();
        for (String text: request.getInstructions()) {
            var vector=new float[WIDTH];
            words(text).forEach(word->vector[Math.floorMod(word.hashCode(),WIDTH)]++);
            rows.add(new Embedding(vector,rows.size()));
        }
        return new EmbeddingResponse(rows);
    }
}
