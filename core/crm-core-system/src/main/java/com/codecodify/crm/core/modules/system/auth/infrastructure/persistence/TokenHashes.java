package com.codecodify.crm.core.modules.system.auth.infrastructure.persistence;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * 会话令牌摘要工具，数据库仅保存 SHA-256 十六进制摘要，不落明文。
 */
public final class TokenHashes {

    private static final HexFormat HEX = HexFormat.of();

    private TokenHashes() {
    }

    /** 计算明文令牌的小写 64 位十六进制 SHA-256 摘要。 */
    public static String sha256(String rawToken) {
        if (rawToken == null) {
            throw new IllegalArgumentException("token 不能为空");
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HEX.formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 算法不可用", e);
        }
    }
}
