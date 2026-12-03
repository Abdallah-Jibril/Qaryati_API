package ps.qaryati.api.security.authentication.application;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Objects;

/** Encrypts verification codes while they await delivery in the mail queue. */
public class PasswordSetupCodeCipher
{
    private static final int KEY_LENGTH_BYTES = 32;
    private static final int NONCE_LENGTH_BYTES = 12;
    private static final int TAG_LENGTH_BITS = 128;

    private final SecretKey secretKey;
    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Creates a password setup code cipher from the supplied values.
     *
     * @param keyBytes the key bytes supplied to this operation
     */
    public PasswordSetupCodeCipher(byte[] keyBytes)
    {
        Objects.requireNonNull(keyBytes, "keyBytes must not be null");

        if (keyBytes.length != KEY_LENGTH_BYTES)
        {
            throw new IllegalArgumentException(
                    "Encryption key must contain 32 bytes"
            );
        }

        this.secretKey = new SecretKeySpec(keyBytes.clone(), "AES");
    }

    /**
     * Encrypts a setup code and returns its ciphertext and nonce for queued delivery.
     *
     * @param code the code that identifies or verifies the record
     * @return the resulting encrypted code
     */
    public EncryptedCode encrypt(String code)
    {
        Objects.requireNonNull(code, "code must not be null");

        byte[] nonce = new byte[NONCE_LENGTH_BYTES];
        secureRandom.nextBytes(nonce);

        try
        {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");

            cipher.init(
                    Cipher.ENCRYPT_MODE,
                    secretKey,
                    new GCMParameterSpec(TAG_LENGTH_BITS, nonce)
            );

            byte[] ciphertext = cipher.doFinal(
                    code.getBytes(StandardCharsets.UTF_8)
            );

            return new EncryptedCode(ciphertext, nonce);
        }
        catch (GeneralSecurityException exception)
        {
            throw new IllegalStateException(
                    "Could not encrypt password setup code",
                    exception
            );
        }
    }

    /**
     * Decrypts a setup code using the ciphertext and nonce recorded with the job.
     *
     * @param ciphertext the ciphertext supplied to this operation
     * @param nonce the nonce supplied to this operation
     * @return the decrypt value
     */
    public String decrypt(byte[] ciphertext, byte[] nonce)
    {
        Objects.requireNonNull(ciphertext, "ciphertext must not be null");
        Objects.requireNonNull(nonce, "nonce must not be null");

        try
        {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");

            cipher.init(
                    Cipher.DECRYPT_MODE,
                    secretKey,
                    new GCMParameterSpec(TAG_LENGTH_BITS, nonce)
            );

            byte[] plaintext = cipher.doFinal(ciphertext);

            return new String(plaintext, StandardCharsets.UTF_8);
        }
        catch (GeneralSecurityException exception)
        {
            throw new IllegalStateException(
                    "Could not decrypt password setup code",
                    exception
            );
        }
    }

    /**
     * Ciphertext and nonce produced when encrypting a verification code.
     *
     * @param ciphertext the ciphertext supplied to this operation
     * @param nonce the nonce supplied to this operation
     */
    public record EncryptedCode(byte[] ciphertext, byte[] nonce)
    {
        /**
         * Creates an encrypted code from the supplied values.
         *
         * @param ciphertext the ciphertext supplied to this operation
         * @param nonce the nonce supplied to this operation
         */
        public EncryptedCode
        {
            ciphertext = ciphertext.clone();
            nonce = nonce.clone();
        }

        /**
         * Returns the ciphertext for this encrypted code.
         *
         * @return the resulting byte[]
         */
        @Override
        public byte[] ciphertext()
        {
            return ciphertext.clone();
        }

        /**
         * Returns the nonce for this encrypted code.
         *
         * @return the resulting byte[]
         */
        @Override
        public byte[] nonce()
        {
            return nonce.clone();
        }

        /**
         * Compares the encrypted code value with another object.
         *
         * @param other the other supplied to this operation
         * @return whether the stated condition holds
         */
        @Override
        public boolean equals(Object other)
        {
            if (this == other)
            {
                return true;
            }

            if (!(other instanceof EncryptedCode(byte[] otherCiphertext, byte[] otherNonce)))
            {
                return false;
            }

            return Arrays.equals(ciphertext, otherCiphertext)
                    && Arrays.equals(nonce, otherNonce);
        }

        /**
         * Returns the hash code of the encrypted code value.
         *
         * @return the computed numeric value
         */
        @Override
        public int hashCode()
        {
            return 31 * Arrays.hashCode(ciphertext) + Arrays.hashCode(nonce);
        }

        /**
         * Returns a diagnostic representation of the encrypted code value.
         *
         * @return the to string value
         */
        @Override
        public String toString()
        {
            return "EncryptedCode[redacted]";
        }
    }
}
