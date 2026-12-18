package core.security.permission;

import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfigurationPackages;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.util.ClassUtils;
import org.springframework.util.ReflectionUtils;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.regex.Pattern;

// Utility class (final + constructor private) chuyên quét toàn bộ @RequirePermission trong Spring context
public final class RequirePermissionScanner {

    // Regex bắt buộc mã quyền viết HOA, bắt đầu bằng chữ cái, có ít nhất 3 cụm nối bởi dấu "_" (VD: IAM_USER_UPDATE)
    private static final Pattern CODE_PATTERN = Pattern.compile("[A-Z][A-Z0-9]*(_[A-Z0-9]+){2,}");
    // Độ dài tối đa của mã quyền, khớp với @Column(length = 100) trong DB
    private static final int MAX_LENGTH = 100;

    // Ngăn không cho khởi tạo instance từ bên ngoài
    private RequirePermissionScanner() {}

    // Quét tất cả bean trong các package gốc của ứng dụng và trả về danh sách (code, resource) hợp lệ
    public static List<PermissionEntry> scan(ListableBeanFactory beanFactory) {
        // Lấy danh sách base package của ứng dụng (nơi đặt @SpringBootApplication) để tránh quét thừa các bean nội bộ của Spring
        List<String> basePackages = AutoConfigurationPackages.has(beanFactory)
                ? AutoConfigurationPackages.get(beanFactory) : List.of();

        // Lưu cặp (code -> resource) trong TreeMap để tự động loại trùng và sắp xếp code theo thứ tự alphabet
        Map<String, String> found = new TreeMap<>();

        // Lấy tên tất cả các bean đã đăng ký trong container:
        // includeNonSingletons = false (chỉ lấy singleton), allowEagerInit = false (không ép khởi tạo sớm các lazy bean)
        for (String name : beanFactory.getBeanNamesForType(Object.class, false, false)) {
            // Lấy kiểu Class của bean mà không ép khởi tạo FactoryBean (allowFactoryBeanInit = false)
            Class<?> type = beanFactory.getType(name, false);
            if (type == null) continue;

            // Bóc lớp proxy (CGLIB/Spring AOP) để lấy đúng class gốc người dùng viết, tránh bị mất annotation
            Class<?> target = ClassUtils.getUserClass(type);

            // Bỏ qua các bean không nằm trong base package của ứng dụng
            if (basePackages.stream().noneMatch(p -> target.getName().startsWith(p))) continue;

            // 1. Quét annotation @RequirePermission gắn ở cấp Class (findMergedAnnotation hỗ trợ cả meta-annotation và kế thừa)
            collect(found, AnnotatedElementUtils.findMergedAnnotation(target, RequirePermission.class),
                    target.getName());

            // 2. Quét annotation @RequirePermission gắn ở từng Method của class (bao gồm cả method kế thừa từ class cha/interface)
            for (Method m : ReflectionUtils.getUniqueDeclaredMethods(target)) {
                // Bỏ qua method cầu nối (do generic sinh ra) và method tổng hợp (do compiler tự sinh) để tránh quét lặp/lệch
                if (m.isBridge() || m.isSynthetic()) continue;
                collect(found, AnnotatedElementUtils.findMergedAnnotation(m, RequirePermission.class),
                        target.getName() + "#" + m.getName());
            }
        }

        // Chuyển Map (code -> resource) thành List bất biến các PermissionEntry
        return found.entrySet().stream()
                .map(e -> new PermissionEntry(e.getKey(), e.getValue()))
                .toList();
    }

    // Validate một annotation tìm được và đưa vào Map kết quả (fail-fast nếu sai format hoặc xung đột resource)
    private static void collect(Map<String, String> found, RequirePermission ann, String where) {
        // Nếu class/method không gắn @RequirePermission thì bỏ qua
        if (ann == null) return;

        // Lấy mã quyền và kiểm tra hợp lệ (không null, không vượt quá 100 ký tự, đúng định dạng MODULE_RESOURCE_ACTION)
        String code = ann.value();
        if (code == null || code.length() > MAX_LENGTH || !CODE_PATTERN.matcher(code).matches()) {
            throw new IllegalStateException(
                    "Invalid @RequirePermission on " + where + ": '" + code + "' (expected MODULE_RESOURCE_ACTION)");
        }

        // Chuẩn hóa resource: nếu bỏ trống hoặc toàn khoảng trắng thì đưa về null, ngược lại cắt khoảng trắng 2 đầu
        String resource = (ann.resource() == null || ann.resource().isBlank())
                ? null
                : ann.resource().trim();

        // Nếu mã quyền này đã gặp trước đó ở class/method khác
        if (found.containsKey(code)) {
            String existing = found.get(code);
            // Cùng 1 code nhưng khai báo 2 resource khác nhau -> báo lỗi ngay lúc khởi động để dev sửa
            if (!Objects.equals(existing, resource)) {
                throw new IllegalStateException(
                        "Conflicting resource for @RequirePermission '" + code + "' on " + where
                                + ": '" + existing + "' vs '" + resource + "'");
            }
            // Trùng code và cùng resource -> hợp lệ, không cần put lại
            return;
        }

        // Lưu cặp (code, resource) mới tìm thấy vào Map
        found.put(code, resource);
    }
}