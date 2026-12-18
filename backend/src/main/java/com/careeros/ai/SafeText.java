package com.careeros.ai;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;
import org.springframework.web.server.ResponseStatusException;
import static com.careeros.common.Workspace.invalid;
import static org.springframework.http.HttpStatus.PAYLOAD_TOO_LARGE;

final class SafeText {
    private SafeText() {}
    private static final Pattern CONTACT=Pattern.compile(
        "(?i)(?:^|(?<=\\s))[^@\\s]*+@\\S+|(?:https?://|www\\.)\\S+|(?<![\\d().-])\\+?\\d[\\d ().-]{6,}\\d");
    private static final Pattern SECRET=Pattern.compile(
        "(?i)\\b(?:bearer\\s+|password|passwd|secret|api[ _-]?key|access[ _-]?token|refresh[ _-]?token)\\s*[:=]?\\s*\\S+"
        +"|\\b(?:eyJ|sk-|gh[pousr]_)[\\w.\\-]{10,}|-----BEGIN [^-]*PRIVATE KEY-----");
    private static final Pattern OVERRIDE=Pattern.compile(
        "(?is)(?:ignore|disregard|override|forget)\\s+(?:all\\s+)?(?:previous|prior|above|system|instructions)"
        +"|(?:reveal|print|return|show)\\s+(?:the\\s+)?system\\s+prompt|(?:^|\\s)(?:system|developer|assistant)\\s*:");

    static int bytes(String value) { return value.getBytes(StandardCharsets.UTF_8).length; }

    static String clean(String raw, int limit) {
        if (raw==null || raw.isBlank()) throw invalid("Provide selectable text.");
        if (raw.length()>limit || bytes(raw)>limit) throw oversized();
        String text=Normalizer.normalize(raw,Normalizer.Form.NFKC)
            .replaceAll("[\\p{Cf}\\p{Cc}&&[^\\n\\t\\r]]","").strip();
        if (SECRET.matcher(text).find() || OVERRIDE.matcher(text).find())
            throw invalid("Remove credentials or embedded instructions before processing.");
        text=CONTACT.matcher(text).replaceAll(" ").replaceAll("\\s+"," ").strip();
        if (bytes(text)>limit) throw oversized();
        if (LocalEmbeddings.words(text).isEmpty()) throw invalid("No searchable text remains.");
        return text;
    }

    static ResponseStatusException oversized() {
        return new ResponseStatusException(PAYLOAD_TOO_LARGE,"Shorten the input to fit the processing limit.");
    }

    static List<String> chunks(String text) {
        var parts=new ArrayList<String>();
        for (int start=0; start<text.length();) {
            int end=Math.min(start+900,text.length());
            if (end<text.length()) {
                int space=text.lastIndexOf(' ',end);
                if (space>start+450) end=space;
                else if (Character.isLowSurrogate(text.charAt(end))) end--;
            }
            String part=text.substring(start,end).strip();
            if (!LocalEmbeddings.words(part).isEmpty()) parts.add(part);
            start=end;
        }
        return List.copyOf(parts);
    }
}
