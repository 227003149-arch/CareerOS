package com.careeros.ai;

import java.util.List;

/** Local processing contract. External providers require a separately scoped consent policy. */
interface ModelProvider {
    List<float[]> embed(List<String> inputs);
    boolean canGenerate();
    String advise(String rules, String evidence);
    String generate(String untrustedText);
    class Retryable extends RuntimeException {}
    class Limited extends RuntimeException {}
    class Invalid extends RuntimeException {}
}
