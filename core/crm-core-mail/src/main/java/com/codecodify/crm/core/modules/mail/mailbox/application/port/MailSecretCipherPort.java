package com.codecodify.crm.core.modules.mail.mailbox.application.port;

/**
 * 邮箱授权码与密码对称加密端口。
 */
public interface MailSecretCipherPort {

    boolean isConfigured();

    String encrypt(String plainText);

    String decrypt(String cipherText);
}
