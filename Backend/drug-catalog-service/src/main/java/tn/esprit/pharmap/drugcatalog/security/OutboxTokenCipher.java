package tn.esprit.pharmap.drugcatalog.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

@Component
public class OutboxTokenCipher {

    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;

    private final SecretKeySpec secretKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public OutboxTokenCipher(
            @Value("${pharmap.security.outbox-token-encryption-key:}") String base64Key) {
        if (base64Key == null || base64Key.isBlank()) {
            secretKey = null;
            return;
        }
        try {
            byte[] key = Base64.getDecoder().decode(base64Key);
            if (key.length != 32) {
                throw new IllegalArgumentException("The outbox token key must decode to exactly 32 bytes");
            }
            secretKey = new SecretKeySpec(key, "AES");
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("PHARMAP_TOKEN_ENCRYPTION_KEY must be valid Base64 for a 32-byte key",
                    exception);
        }
    }

    public String encrypt(String token, String eventId) {
        if (secretKey == null) {
            throw new TokenEncryptionException("PHARMAP_TOKEN_ENCRYPTION_KEY is required for JWT outbox events");
        }
        byte[] iv = new byte[IV_LENGTH];
        secureRandom.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            cipher.updateAAD(eventId.getBytes(StandardCharsets.UTF_8));
            byte[] encrypted = cipher.doFinal(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(
                    ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array());
        } catch (GeneralSecurityException exception) {
            throw new TokenEncryptionException("Could not encrypt the outbox authorization token", exception);
        }
    }

    public String decrypt(String encryptedToken, String eventId) {
        if (secretKey == null) {
            throw new TokenEncryptionException("PHARMAP_TOKEN_ENCRYPTION_KEY is required to publish JWT outbox events");
        }
        try {
            byte[] payload = Base64.getDecoder().decode(encryptedToken);
            if (payload.length <= IV_LENGTH) {
                throw new IllegalArgumentException("Encrypted token payload is too short");
            }
            ByteBuffer buffer = ByteBuffer.wrap(payload);
            byte[] iv = new byte[IV_LENGTH];
            buffer.get(iv);
            byte[] ciphertext = new byte[buffer.remaining()];
            buffer.get(ciphertext);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            cipher.updateAAD(eventId.getBytes(StandardCharsets.UTF_8));
            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            throw new TokenEncryptionException("Could not decrypt the outbox authorization token", exception);
        }
    }

    public static class TokenEncryptionException extends RuntimeException {
        public TokenEncryptionException(String message) {
            super(message);
        }

        public TokenEncryptionException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
