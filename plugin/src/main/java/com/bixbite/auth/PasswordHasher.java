package com.bixbite.auth;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/** Hachage des mots de passe : PBKDF2WithHmacSHA256, sel de 16 octets, clé de 256 bits. Lent par conception : hors thread principal. */
final class PasswordHasher {

    record Hashed(String salt, String hash, int iterations) {
    }

    static final int ITERATIONS = 120_000;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordHasher() {
    }

    static Hashed hash(String password) {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        return new Hashed(Base64.getEncoder().encodeToString(salt),
                Base64.getEncoder().encodeToString(derive(password, salt, ITERATIONS)), ITERATIONS);
    }

    static boolean verify(String password, AuthAccount account) {
        byte[] expected = Base64.getDecoder().decode(account.hash);
        byte[] actual = derive(password, Base64.getDecoder().decode(account.salt), account.iterations);
        return MessageDigest.isEqual(expected, actual);
    }

    private static byte[] derive(String password, byte[] salt, int iterations) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, 256);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException("PBKDF2 indisponible", e);
        }
    }
}
