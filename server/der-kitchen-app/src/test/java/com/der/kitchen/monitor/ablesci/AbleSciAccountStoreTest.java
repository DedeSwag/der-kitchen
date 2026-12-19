package com.der.kitchen.monitor.ablesci;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import static org.assertj.core.api.Assertions.*;

class AbleSciAccountStoreTest {
    @TempDir Path directory;
    private final ObjectMapper mapper = new ObjectMapper();

    @Test void savesWithoutReturningPasswordAndSurvivesRestart() throws Exception {
        var store = new AbleSciAccountStore(mapper, directory.toString());
        var status = store.save("user@example.com", "test-password");
        assertThat(mapper.writeValueAsString(status)).doesNotContain("password");
        var reopened = new AbleSciAccountStore(mapper, directory.toString());
        assertThat(reopened.require(status.accountId()).password).isEqualTo("test-password");
        var original = reopened.require(status.accountId());
        reopened.save("user@example.com", "");
        assertThat(reopened.require(status.accountId()).profileId).isEqualTo(original.profileId);
        reopened.save("user@example.com", "new-password");
        assertThat(reopened.require(status.accountId()).profileId).isNotEqualTo(original.profileId);
    }

    @Test void rejectsMissingPasswordAndInvalidatesOldAccountReference() {
        var store = new AbleSciAccountStore(mapper, directory.toString());
        assertThat(store.status().configured()).isFalse();
        assertThatThrownBy(() -> store.save("user@example.com", "")).hasMessageContaining("必须填写密码");
        var first = store.save("user@example.com", "test-password");
        assertThatThrownBy(() -> store.save("new@example.com", "")).hasMessageContaining("必须填写密码");
        store.save("new@example.com", "second-password");
        assertThatThrownBy(() -> store.require(first.accountId())).hasMessageContaining("账号已更换");
    }
}
