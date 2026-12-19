package core.security.config;

import core.common.Actor;
import core.common.ActorProvider;
import core.security.audit.AuthenticatedUser;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.ClassUtils;
import org.springframework.web.context.request.RequestContextHolder;

import java.util.Set;

@AutoConfiguration
@ConditionalOnClass(name = "org.springframework.security.core.context.SecurityContextHolder")
public class SecurityAuditAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean(ActorProvider.class)
    ActorProvider securityActorProvider() {
        return () -> resolveActor(SecurityContextHolder.getContext().getAuthentication());
    }

    private static final boolean WEB_PRESENT = ClassUtils.isPresent(
            "org.springframework.web.context.request.RequestContextHolder",
            SecurityAuditAutoConfiguration.class.getClassLoader()
    );

    private static Actor resolveActor(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) {
            return isWebRequest() ? Actor.ANONYMOUS : Actor.SYSTEM;
        }
        if (auth instanceof AnonymousAuthenticationToken) {
            return Actor.ANONYMOUS;
        }
        if (auth.getPrincipal() instanceof AuthenticatedUser user) {
            return new Actor(user.userId(), user.username(), user.permissionGroupIds());
        }
        return new Actor(null, auth.getName(), Set.of());
    }

    private static boolean isWebRequest() {
        return WEB_PRESENT && WebRequestHelper.inRequest();
    }

    private static final class WebRequestHelper {
        static boolean inRequest() {
            return RequestContextHolder.getRequestAttributes() != null;
        }
    }
}
