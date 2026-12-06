package com.codecodify.crm.core.modules.mail.mailbox.infrastructure.crypto;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.mail.MailErrorCodes;
import com.codecodify.crm.core.modules.mail.mailbox.application.port.MailSecretCipherPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * 基于 {@code CRM_SECRET_KEY} 派生的 AES-256-GCM 邮箱授权码加密器：
 * 启动阶段允许密钥为空（不影响非邮件功能启动），但实际存取或加解密邮箱凭据时严格拒绝未配置的请求。
 */
@Component
public class AesGcmMailSecretCipher implements MailSecretCipherPort {

    private static final String PREFIX = "v1:";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int MIN_SECRET_KEY_LENGTH = 16;
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;

    private final SecretKey secretKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public AesGcmMailSecretCipher(@Value("${crm.mail.secret-key:}") String configuredSecretKey) {
        String normalized = configuredSecretKey == null ? "" : configuredSecretKey.trim();
        this.secretKey = normalized.length() >= MIN_SECRET_KEY_LENGTH ? deriveAes256Key(normalized) : null;
    }

    @Override
    public boolean isConfigured() {
        return secretKey != null;
    }

    @Override
    public String encrypt(String plainText) {
        SecretKey key = requireKey();
        if (plainText == null || plainText.isEmpty()) {
            throw new IllegalArgumentException("待加密凭据不能为空");
        }
        byte[] iv = new byte[GCM_IV_BYTES];
        secureRandom.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] cipherBytes = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[iv.length + cipherBytes.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(cipherBytes, 0, combined, iv.length, cipherBytes.length);
            return PREFIX + Base64.getEncoder().encodeToString(combined);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("邮箱凭据加密失败", ex);
        }
    }

    @Override
    public String decrypt(String cipherText) {
        SecretKey key = requireKey();
        if (cipherText == null || !cipherText.startsWith(PREFIX)) {
            throw new BusinessException(MailErrorCodes.MAIL_SECRET_KEY_NOT_CONFIGURED);
        }
        byte[] combined;
        try {
            combined = Base64.getDecoder().decode(cipherText.substring(PREFIX.length()));
        } catch (IllegalArgumentException ex) {
            var err = new BusinessException(MailErrorCodes.MAIL_SECRET_KEY_NOT_CONFIGURED);
            err.initCause(ex);
            throw err;
        }
        if (combined.length <= GCM_IV_BYTES + (GCM_TAG_BITS / 8)) {
            throw new BusinessException(MailErrorCodes.MAIL_SECRET_KEY_NOT_CONFIGURED);
        }
        byte[] iv = Arrays.copyOfRange(combined, 0, GCM_IV_BYTES);
        byte[] payload = Arrays.copyOfRange(combined, GCM_IV_BYTES, combined.length);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] plainBytes = cipher.doFinal(payload);
            return new String(plainBytes, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException ex) {
            var err = new BusinessException(MailErrorCodes.MAIL_SECRET_KEY_NOT_CONFIGURED);
            err.initCause(ex);
            throw err;
        }
    }

    private SecretKey requireKey() {
        if (secretKey == null) {
            throw new BusinessException(MailErrorCodes.MAIL_SECRET_KEY_NOT_CONFIGURED);
        }
        return secretKey;
    }

    private static SecretKey deriveAes256Key(String secret) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(secret.getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(digest, "AES");
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("初始化 SHA-256 密钥派生失败", ex);
        }
    }
}
