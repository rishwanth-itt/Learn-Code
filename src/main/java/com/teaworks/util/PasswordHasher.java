package com.teaworks.util;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;

public final class PasswordHasher {

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int ITERATIONS = 65_536;
    private static final int KEY_LENGTH_BITS = 256;
    private static final int SALT_BYTES = 16;
    private static final String HASH_SEPARATOR = ":";
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordHasher() {
    }

    public static String hash(String rawSecret) {
        validateSecret(rawSecret);
        byte[] salt = generateSalt();
        byte[] derivedKey = deriveKey(rawSecret, salt);
        return formatStoredHash(salt, derivedKey);
    }

    public static boolean verify(String rawSecret, String storedHash) {
        if (isBlank(rawSecret) || isMalformedHash(storedHash)) {
            return false;
        }
        String[] parts = storedHash.split(HASH_SEPARATOR, 2);
        return matchesDerivedKey(rawSecret, parts[0], parts[1]);
    }

    private static void validateSecret(String rawSecret) {
        if (isBlank(rawSecret)) {
            throw new IllegalArgumentException("Password or PIN cannot be empty");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isEmpty();
    }

    private static byte[] generateSalt() {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        return salt;
    }

    private static String formatStoredHash(byte[] salt, byte[] derivedKey) {
        Base64.Encoder encoder = Base64.getEncoder();
        return encoder.encodeToString(salt) + HASH_SEPARATOR + encoder.encodeToString(derivedKey);
    }

    private static boolean isMalformedHash(String storedHash) {
        return storedHash == null || !storedHash.contains(HASH_SEPARATOR);
    }

    private static boolean matchesDerivedKey(String rawSecret, String encodedSalt, String encodedExpected) {
        try {
            byte[] salt = Base64.getDecoder().decode(encodedSalt);
            byte[] expected = Base64.getDecoder().decode(encodedExpected);
            byte[] actual = deriveKey(rawSecret, salt);
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException invalidBase64) {
            return false;
        }
    }

    private static byte[] deriveKey(String rawSecret, byte[] salt) {
        PBEKeySpec spec = new PBEKeySpec(rawSecret.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS);
        try {
            return generatePbkdf2Key(spec);
        } finally {
            spec.clearPassword();
        }
    }

    private static byte[] generatePbkdf2Key(PBEKeySpec spec) {
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHM);
            return factory.generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("Password hashing failed for algorithm " + ALGORITHM, e);
        }
    }
}
