package com.careeros.resume;

import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.assertj.core.api.Assertions.*;

class SupabaseObjectsTests {
    @Test void acceptsOnlyPrivateBoundedObjectsAndNeverOverwrites() throws Exception {
        var id=UUID.randomUUID();
        try (var fixture=new StorageFixture()) {
            var storage=fixture.storage;
            byte[] pdf=new byte[ResumeService.MAX_BYTES];
            storage.write(id,pdf);
            assertThat(storage.read(id)).isEqualTo(pdf);
            assertThatThrownBy(()->storage.write(id,new byte[]{1})).isInstanceOf(ResponseStatusException.class);
            fixture.objects.put(id+".pdf",new byte[ResumeService.MAX_BYTES+1]);
            assertThatThrownBy(()->storage.read(id)).isInstanceOf(ResponseStatusException.class);
            assertThat(storage.remove(id)).isTrue();
            assertThatThrownBy(()->storage.read(id)).hasMessageContaining("503");
            fixture.publicBucket=true;
            assertThatThrownBy(()->storage.write(id,pdf)).hasMessageContaining("503");
            assertThat(fixture.objects).isEmpty();
            fixture.redirect=true;
            assertThatThrownBy(storage::checkBucket).hasMessageContaining("503");
            assertThat(storage.remove(id)).isFalse();
        }
    }

    @Test void rejectsArbitraryHostsAndHidesTransportDetails() throws Exception {
        assertThatIllegalStateException().isThrownBy(()->new SupabaseObjects("evil.invalid","marker"))
            .withMessageNotContaining("marker");
        assertThatIllegalStateException().isThrownBy(()->new SupabaseObjects("a".repeat(20),"marker"));
        assertThat(new SupabaseObjects("a".repeat(20),"sb_secret_"+UUID.randomUUID())).isNotNull();
        var stopped=new StorageFixture();
        stopped.close();
        assertThatThrownBy(()->stopped.storage.read(UUID.randomUUID())).hasMessageContaining("503")
            .hasMessageNotContaining("127.0.0.1");
        assertThat(stopped.storage.remove(UUID.randomUUID())).isFalse();
        var files=org.mockito.Mockito.mock(PrivateFiles.class);
        org.mockito.Mockito.when(files.remote()).thenReturn(true);
        assertThatThrownBy(()->new ResumeService(null,files,null,1000)
            .upload(UUID.randomUUID(),"Sample",null,false,null,false))
            .hasMessageContaining("Confirm private cloud storage");
    }
}
