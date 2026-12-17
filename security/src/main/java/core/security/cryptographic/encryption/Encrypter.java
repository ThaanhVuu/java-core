package core.security.cryptographic.encryption;

public interface Encrypter {
    String encrypt(String plaintext);
    String decrypt(String token);
}
