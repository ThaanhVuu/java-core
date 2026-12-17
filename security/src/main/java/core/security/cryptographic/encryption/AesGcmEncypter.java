package core.security.cryptographic.encryption;

import core.common.exception.AppException;
import core.common.exception.CommonError;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Mã hoá/giải mã AES-256-GCM với khoá bí mật là chuỗi độ dài tuỳ ý.
 * Đầu ra: Base64URL(IV 12 byte || ciphertext || tag). Thread-safe, dùng làm singleton.
 */
public final class AesGcmEncypter implements Encrypter{
    private static final byte[] KDF_SALT = "63479ad69a090b258277ec8fba6f99419a2ffb248981510657c944ccd1148e97".getBytes(StandardCharsets.UTF_8);
    private static final int KDF_ITERATIONS = 100_000;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private final SecretKeySpec key;

    public AesGcmEncypter(String secret) {
        if (secret == null || secret.isEmpty()) {
            throw AppException.internal(CommonError.commonNotInstallSecretKey());
        }
        try {
            PBEKeySpec spec = new PBEKeySpec(secret.toCharArray(), KDF_SALT, KDF_ITERATIONS, 256);
            byte[] raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
            this.key = new SecretKeySpec(raw, "AES");
        } catch (GeneralSecurityException e) {
            throw AppException.internal(CommonError.commonKeyError(), e);
        }
    }

    public String encrypt(String plaintext) {
        if (plaintext == null) {
            throw AppException.badRequest(CommonError.commonBadRequest());
        }
        try {
            byte[] iv = new byte[IV_BYTES];
            RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] enc = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            return ENCODER.encodeToString(
                    ByteBuffer.allocate(IV_BYTES + enc.length).put(iv).put(enc).array());
        } catch (GeneralSecurityException e) {
            throw AppException.internal(CommonError.commonEncryptFailed(), e);
        }
    }

    /** @throws AppException 400 nếu sai định dạng, bị sửa hoặc sai khoá */
    public String decrypt(String token) {
        if (token == null || token.isBlank()) {
            throw AppException.badRequest(CommonError.commonBadRequest());
        }
        try {
            byte[] all = DECODER.decode(token);
            if (all.length <= IV_BYTES + TAG_BITS / 8) {
                throw AppException.badRequest(CommonError.commonBadRequest());
            }
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, all, 0, IV_BYTES));
            return new String(cipher.doFinal(all, IV_BYTES, all.length - IV_BYTES), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw AppException.badRequest(CommonError.commonBadRequest(), e);
        }
    }
}