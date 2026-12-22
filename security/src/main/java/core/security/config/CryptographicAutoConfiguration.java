package core.security.config;

import core.security.cryptographic.encoder.*;
import core.security.cryptographic.encryption.AesGcmEncypter;
import core.security.cryptographic.encryption.Encrypter;
import core.security.cryptographic.encryption.EncrypterNames;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@AutoConfiguration
public class CryptographicAutoConfiguration {

    @Bean(HasherNames.BYCRYPT)
    @Primary
    @ConditionalOnMissingBean(name = HasherNames.BYCRYPT)
    Encoder bcryptEncoder() {
        return new BcryptEncoder();
    }

    @Bean(HasherNames.SHA256)
    @ConditionalOnMissingBean(name = HasherNames.SHA256)
    Encoder sha256Encoder() {
        return new Sha256Encoder();
    }

    @Bean(HasherNames.HMAC)
    @ConditionalOnMissingBean(name = HasherNames.HMAC)
    @ConditionalOnProperty(prefix = "core.security.hmac", name = "secret_key")
    Encoder hmacEncoder(@Value("${core.security.hmac.secret-key}") String secretKey) {
        return new HmacEncoder(secretKey);
    }

    @Bean(EncrypterNames.AESGCM)
    @ConditionalOnMissingBean(name = EncrypterNames.AESGCM)
    @ConditionalOnProperty(prefix = "core.security.aesgcm", name = "secret_key")
    Encrypter aesGcmEncrypter(@Value("${core.security.aesgcm.secret-key}") String secretKey) {
        return new AesGcmEncypter(secretKey);
    }
}
