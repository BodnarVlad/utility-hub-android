package com.example.utilityhub.activities;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;

final class VaultCrypto {
    private static final String ALIAS = "utility_hub_vault_v1";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final SecureRandom RANDOM = new SecureRandom();

    private VaultCrypto() {}

    static byte[] salt() {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        return salt;
    }

    static byte[] pinHash(char[] pin, byte[] salt) throws GeneralSecurityException {
        var parameters = new PBEKeySpec(pin, salt, 210_000, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(parameters).getEncoded();
        } finally {
            parameters.clearPassword();
        }
    }

    private static SecretKey key() throws GeneralSecurityException, IOException {
        var store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.getKey(ALIAS, null) instanceof SecretKey found) return found;
        var generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS,
            KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).build());
        return generator.generateKey();
    }

    static String encrypt(String message) throws GeneralSecurityException, IOException {
        var cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, key());
        return encode(cipher.getIV()) + ":" + encode(cipher.doFinal(message.getBytes(StandardCharsets.UTF_8)));
    }

    static String decrypt(String packed) throws GeneralSecurityException, IOException {
        String[] parts = packed.split(":", 2);
        if (parts.length != 2) throw new GeneralSecurityException("Invalid vault format");
        var cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, decode(parts[0])));
        return new String(cipher.doFinal(decode(parts[1])), StandardCharsets.UTF_8);
    }

    static String generate(int length) {
        String[] categories = {"ABCDEFGHJKLMNPQRSTUVWXYZ", "abcdefghijkmnopqrstuvwxyz",
                               "23456789", "!@#$%*-_+?"};
        if (length < 8 || length > 32) throw new IllegalArgumentException("Password length");
        String alphabet = String.join("", categories);
        var result = new char[length];
        for (int i = 0; i < categories.length; i++) {
            result[i] = categories[i].charAt(RANDOM.nextInt(categories[i].length()));
        }
        for (int i = categories.length; i < length; i++) result[i] = alphabet.charAt(RANDOM.nextInt(alphabet.length()));
        for (int i = length - 1; i > 0; i--) {
            int j = RANDOM.nextInt(i + 1);
            char current = result[i];
            result[i] = result[j];
            result[j] = current;
        }
        return new String(result);
    }

    static String encode(byte[] value) { return Base64.encodeToString(value, Base64.NO_WRAP); }
    static byte[] decode(String value) { return Base64.decode(value, Base64.NO_WRAP); }
}
