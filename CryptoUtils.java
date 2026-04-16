import javax.crypto.*;
import javax.crypto.spec.*;
import java.security.*;
import java.security.spec.*;
import java.util.Base64;

/**
 * CryptoUtils — handles all cryptographic operations.
 *
 * Key-exchange flow:
 *   1. Server generates RSA-2048 key-pair on startup.
 *   2. Server sends its RSA public key to the client (Base64).
 *   3. Client generates a random AES-256 key + IV.
 *   4. Client encrypts the AES key+IV with the server's RSA public key → sends.
 *   5. Server decrypts with RSA private key → recovers AES key+IV.
 *   6. All subsequent chat messages are encrypted with AES-256/CBC.
 */
public class CryptoUtils {

    // ── RSA ──────────────────────────────────────────────────────────────────

    /** Generate a fresh RSA-2048 key-pair for the server. */
    public static KeyPair generateRSAKeyPair() throws NoSuchAlgorithmException {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        return kpg.generateKeyPair();
    }

    /** Encode an RSA public key as Base64 for transmission over the socket. */
    public static String encodePublicKey(PublicKey key) {
        return Base64.getEncoder().encodeToString(key.getEncoded());
    }

    /** Reconstruct an RSA PublicKey from its Base64-encoded form. */
    public static PublicKey decodePublicKey(String b64) throws Exception {
        byte[] bytes = Base64.getDecoder().decode(b64);
        KeyFactory kf = KeyFactory.getInstance("RSA");
        return kf.generatePublic(new X509EncodedKeySpec(bytes));
    }

    /**
     * RSA-encrypt a byte array with the given public key.
     * Used by the client to wrap the AES session key.
     */
    public static String rsaEncrypt(byte[] data, PublicKey pub) throws Exception {
        Cipher cipher = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
        cipher.init(Cipher.ENCRYPT_MODE, pub);
        return Base64.getEncoder().encodeToString(cipher.doFinal(data));
    }

    /**
     * RSA-decrypt a Base64-encoded ciphertext with the private key.
     * Used by the server to unwrap the AES session key.
     */
    public static byte[] rsaDecrypt(String b64Cipher, PrivateKey priv) throws Exception {
        Cipher cipher = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
        cipher.init(Cipher.DECRYPT_MODE, priv);
        return cipher.doFinal(Base64.getDecoder().decode(b64Cipher));
    }

    // ── AES ──────────────────────────────────────────────────────────────────

    /** Generate a cryptographically-random 256-bit AES key. */
    public static SecretKey generateAESKey() throws NoSuchAlgorithmException {
        KeyGenerator kg = KeyGenerator.getInstance("AES");
        kg.init(256);
        return kg.generateKey();
    }

    /** Generate a random 16-byte IV for AES/CBC. */
    public static byte[] generateIV() {
        byte[] iv = new byte[16];
        new SecureRandom().nextBytes(iv);
        return iv;
    }

    /**
     * AES-256/CBC encrypt a plain-text message.
     * @return  Base64(IV) + ":" + Base64(ciphertext)
     */
    public static String aesEncrypt(String plaintext, SecretKey key, byte[] iv) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.ENCRYPT_MODE, key, new IvParameterSpec(iv));
        byte[] encrypted = cipher.doFinal(plaintext.getBytes("UTF-8"));
        return Base64.getEncoder().encodeToString(iv)
             + ":" + Base64.getEncoder().encodeToString(encrypted);
    }

    /**
     * AES-256/CBC decrypt a message that was produced by {@link #aesEncrypt}.
     * The IV is read from the first field of the colon-separated token.
     */
    public static String aesDecrypt(String token, SecretKey key) throws Exception {
        String[] parts = token.split(":", 2);
        byte[] iv         = Base64.getDecoder().decode(parts[0]);
        byte[] ciphertext = Base64.getDecoder().decode(parts[1]);
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.DECRYPT_MODE, key, new IvParameterSpec(iv));
        return new String(cipher.doFinal(ciphertext), "UTF-8");
    }

    // ── Serialisation helpers for the AES session key ────────────────────────

    /** Encode an AES SecretKey as Base64 for bundling with the RSA payload. */
    public static String encodeAESKey(SecretKey key) {
        return Base64.getEncoder().encodeToString(key.getEncoded());
    }

    /** Reconstruct a SecretKey from its Base64-encoded raw bytes. */
    public static SecretKey decodeAESKey(String b64) {
        byte[] raw = Base64.getDecoder().decode(b64);
        return new SecretKeySpec(raw, "AES");
    }
}
