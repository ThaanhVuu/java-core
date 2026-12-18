package core.security.permission;

import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.security.core.annotation.AnnotationTemplateExpressionDefaults;

@AutoConfiguration
@ConditionalOnClass(name = "org.springframework.security.access.prepost.PreAuthorize")
public class PermissionCatalogAutoConfiguration {

    @Bean
    static PermissionCatalog permissionCatalog(ListableBeanFactory beanFactory,
                                               ObjectProvider<PermissionRegistrar> registrar) {
        return new PermissionCatalog(beanFactory, registrar);
    }

    @Bean
    @ConditionalOnMissingBean
    static AnnotationTemplateExpressionDefaults annotationTemplateExpressionDefaults() {
        return new AnnotationTemplateExpressionDefaults();
    }
}
