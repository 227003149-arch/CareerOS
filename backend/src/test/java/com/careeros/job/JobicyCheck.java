package com.careeros.job;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class JobicyCheck {
    // Explicit opt-in only. Normal Maven and smoke runs never contact a jobs service.
    @Test void publicBatch() {
        var rows=new Jobicy().fetch();
        assertThat(rows).hasSizeLessThanOrEqualTo(50).allMatch(j->j.url().startsWith("https://jobicy.com/jobs/"));
        System.out.println("Anonymous Jobicy records parsed: "+rows.size());
    }
}
