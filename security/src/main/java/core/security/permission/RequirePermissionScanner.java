package core.security.permission;

import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfigurationPackages;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.util.ClassUtils;
import org.springframework.util.ReflectionUtils;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

public final class RequirePermissionScanner {

    private static final Pattern CODE_PATTERN = Pattern.compile("[A-Z][A-Z0-9]*(_[A-Z0-9]+){2,}");
    private static final int MAX_LENGTH = 100;

    private RequirePermissionScanner() {}

    public static List<String> scan(ListableBeanFactory beanFactory) {
        List<String> basePackages = AutoConfigurationPackages.has(beanFactory)
                ? AutoConfigurationPackages.get(beanFactory) : List.of();
        Set<String> found = new TreeSet<>();

        for (String name : beanFactory.getBeanNamesForType(Object.class, false, false)) {
            Class<?> type = beanFactory.getType(name, false);
            if (type == null) continue;
            Class<?> target = ClassUtils.getUserClass(type);
            if (basePackages.stream().noneMatch(p -> target.getName().startsWith(p))) continue;

            collect(found, AnnotatedElementUtils.findMergedAnnotation(target, RequirePermission.class),
                    target.getName());
            for (Method m : ReflectionUtils.getUniqueDeclaredMethods(target)) {
                if (m.isBridge() || m.isSynthetic()) continue;
                collect(found, AnnotatedElementUtils.findMergedAnnotation(m, RequirePermission.class),
                        target.getName() + "#" + m.getName());
            }
        }
        return List.copyOf(found);
    }

    private static void collect(Set<String> found, RequirePermission ann, String where) {
        if (ann == null) return;
        String code = ann.value();
        if (code == null || code.length() > MAX_LENGTH || !CODE_PATTERN.matcher(code).matches()) {
            throw new IllegalStateException(
                    "Invalid @RequirePermission on " + where + ": '" + code + "' (expected MODULE_RESOURCE_ACTION)");
        }
        found.add(code);
    }
}
