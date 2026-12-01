package com.itismob.s02.group5.animomap.data;

import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Turns passwords into salted hashes, so the real password is never saved.
 * The salt is random for every account, so two people with the same password get different hashes.
 * Uses PBKDF2, which is built into Java and works on every Android version this app supports.
 */
public final class PasswordHasher {

    private static final String ALGORITHM = "PBKDF2WithHmacSHA1";
    private static final int ITERATIONS = 120000;   // repeats the hashing to slow down guessing
    private static final int HASH_BITS = 256;
    private static final int SALT_BYTES = 16;

    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordHasher() {
    }

    /*
     * NEW SALT: random bytes, saved next to the hash.
     */
    public static String newSalt() {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        return Base64.encodeToString(salt, Base64.NO_WRAP);
    }

    /*
     * HASH: the password mixed with the salt. The same password and salt always give the same hash.
     */
    public static String hash(String password, String salt) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(),
                Base64.decode(salt, Base64.NO_WRAP), ITERATIONS, HASH_BITS);
        try {
            byte[] hash = SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
            return Base64.encodeToString(hash, Base64.NO_WRAP);
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("Password hashing isn't available on this phone", e);
        } finally {
            spec.clearPassword();
        }
    }

    /*
     * MATCHES: true if the typed password gives the saved hash.
     */
    public static boolean matches(String password, String salt, String savedHash) {
        byte[] typed = hash(password, salt).getBytes(StandardCharsets.UTF_8);
        byte[] saved = savedHash.getBytes(StandardCharsets.UTF_8);
        // Compares in fixed time, so the check can't leak how close a guess was
        return MessageDigest.isEqual(typed, saved);
    }
}