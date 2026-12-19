package com.careeros.common;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.*;
import static org.assertj.core.api.Assertions.*;

@ExtendWith(OutputCaptureExtension.class)
class ApiErrorsTests {
    @Test void unexpectedErrorsOmitPrivateMessagesInBothChannels(CapturedOutput output) {
        var error=new ApiErrors().unexpected(new IllegalStateException("SyntheticPrivateMarker"));
        assertThat(error.getStatus()).isEqualTo(500);
        assertThat(error.toString()).doesNotContain("SyntheticPrivateMarker");
        var id=error.getProperties().get("reference");
        assertThat(id).isInstanceOf(java.util.UUID.class);
        assertThat(output.getAll()).contains(id.toString()).doesNotContain("SyntheticPrivateMarker");
    }
}
