package com.careeros.job;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class JobicyTests {
    private static final String SINGLE="""
        {"jobs":[{"id":14,"companyName":"Sample &amp; Co","jobTitle":"Java developer",
            "jobDescription":"<p>Practice <strong>SQL</strong></p>","url":"https://jobicy.com/jobs/fixture"}]}
        """;

    @Test void parserUsesSourceLinksAndPlainTextOnly() throws IOException {
        var row=Jobicy.parse(SINGLE.getBytes()).getFirst();
        assertThat(row.company()).isEqualTo("Sample & Co");
        assertThat(row.description()).isEqualTo("Practice SQL");
        assertThat(Jobicy.parse("{\"jobs\":[]}".getBytes())).isEmpty();
        for(var bad:List.of("{", "{}", "{\"jobs\":[{}]}",SINGLE.replace("jobicy.com","jobicy.com.example.invalid"),
                SINGLE.replace("https://","http://"),SINGLE.replace("14","0"),
                SINGLE.replace("\"id\":14","\"id\":14,\"expiryDate\":\"2010-01-01T00:00:00Z\""))) {
            assertThatThrownBy(()->Jobicy.parse(bad.getBytes())).isInstanceOf(IOException.class);
        }
        assertThatThrownBy(()->Jobicy.parse(new byte[4000001])).isInstanceOf(IOException.class);
    }

    @Test void cooldownUnderstandsAbsoluteAndRelativeRetryAfter() {
        assertThat(Jobicy.retry("3600")).isAfter(Instant.now().plusSeconds(3500));
        assertThat(Jobicy.retry("Wed, 21 Oct 2015 07:28:00 GMT")).isEqualTo(Instant.parse("2015-10-21T07:28:00Z"));
        assertThat(Jobicy.retry("invalid")).isNull();
    }

    @Test void matchingUsesCompleteTermsAndOneWeightPerCategory() {
        var listing=new JobRepository.Listing(null,"Example","JavaScript engineer","Anywhere","Senior",true,
            "https://example.invalid","Build with C++ and SQL",true,false,null,true);
        var profile=new JobRepository.Profile("Java","Java developer",null,"Junior","Pune");
        assertThat(new Matching(profile,List.of()).rank(listing).score()).isZero();
        var result=new Matching(profile,List.of("C++","SQL")).rank(listing);
        assertThat(result.score()).isEqualTo(35);
        assertThat(result.reasons().getFirst()).contains("C++","SQL").doesNotContain("Java");
    }
}
