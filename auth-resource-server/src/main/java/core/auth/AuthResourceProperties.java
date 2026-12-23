package core.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "core.auth")
public class AuthResourceProperties {
    private boolean enabled = true;
    private String jwksUri;
    private boolean dpopRequired = true;
    private boolean checkSessionWhitelist = true;
    private String sessionKeyPrefix = "auth:session:";
    private List<String> publicPaths = List.of(
            "/actuator/**",
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/v3/api-docs/**"
    );

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getJwksUri() {
        return jwksUri;
    }

    public void setJwksUri(String jwksUri) {
        this.jwksUri = jwksUri;
    }

    public boolean isDpopRequired() {
        return dpopRequired;
    }

    public void setDpopRequired(boolean dpopRequired) {
        this.dpopRequired = dpopRequired;
    }

    public boolean isCheckSessionWhitelist() {
        return checkSessionWhitelist;
    }

    public void setCheckSessionWhitelist(boolean checkSessionWhitelist) {
        this.checkSessionWhitelist = checkSessionWhitelist;
    }

    public String getSessionKeyPrefix() {
        return sessionKeyPrefix;
    }

    public void setSessionKeyPrefix(String sessionKeyPrefix) {
        this.sessionKeyPrefix = sessionKeyPrefix;
    }

    public List<String> getPublicPaths() {
        return publicPaths;
    }

    public void setPublicPaths(List<String> publicPaths) {
        this.publicPaths = publicPaths;
    }
}
