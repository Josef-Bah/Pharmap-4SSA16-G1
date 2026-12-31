package tn.esprit.pharmap.drugcatalog.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OutboxTokenCipherTest {

    private static final String KEY = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    @Test
    void encryptsAndDecryptsTokensBoundToTheirOutboxEvent() {
        OutboxTokenCipher cipher = new OutboxTokenCipher(KEY);

        String encrypted = cipher.encrypt("caller-jwt", "event-1");

        assertThat(encrypted).isNotEqualTo("caller-jwt");
        assertThat(cipher.decrypt(encrypted, "event-1")).isEqualTo("caller-jwt");
        assertThatThrownBy(() -> cipher.decrypt(encrypted, "event-2"))
                .isInstanceOf(OutboxTokenCipher.TokenEncryptionException.class);
    }

    @Test
    void refusesToPersistTokensWhenNoEncryptionKeyIsConfigured() {
        OutboxTokenCipher cipher = new OutboxTokenCipher("");

        assertThatThrownBy(() -> cipher.encrypt("caller-jwt", "event-1"))
                .isInstanceOf(OutboxTokenCipher.TokenEncryptionException.class)
                .hasMessageContaining("PHARMAP_TOKEN_ENCRYPTION_KEY");
    }
}
