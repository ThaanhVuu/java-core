package core.security.permission;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.SmartInitializingSingleton;

import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

@Slf4j
// Điều phối việc quét quyền khi ứng dụng khởi động xong (SmartInitializingSingleton)
// và dọn dẹp thread nền khi ứng dụng tắt (DisposableBean)
public final class PermissionCatalog implements SmartInitializingSingleton, DisposableBean {

    // Thời gian chờ ban đầu (10 giây) trước khi thử đồng bộ lại lần đầu nếu gửi lỗi
    private static final long INITIAL_RETRY_DELAY_SECONDS = 10;
    // Trần thời gian chờ tối đa (300 giây = 5 phút) cho cơ chế exponential backoff
    private static final long MAX_RETRY_DELAY_SECONDS = 300;

    // Dùng để truyền cho scanner duyệt qua toàn bộ bean trong Spring context
    private final ListableBeanFactory beanFactory;
    // Lấy bean PermissionRegistrar theo kiểu tùy chọn (không bắt buộc phải có bean này mới khởi động được app)
    private final ObjectProvider<PermissionRegistrar> registrar;
    // Giữ tham chiếu an toàn giữa các luồng (thread-safe) tới executor chạy nền để có thể hủy khi shutdown app
    private final AtomicReference<ScheduledExecutorService> scheduler = new AtomicReference<>();
    // Danh sách quyền quét được; dùng volatile để đảm bảo mọi thread (kể cả thread nền) luôn đọc được giá trị mới nhất
    private volatile List<PermissionEntry> permissions = List.of();

    public PermissionCatalog(ListableBeanFactory beanFactory, ObjectProvider<PermissionRegistrar> registrar) {
        this.beanFactory = beanFactory;
        this.registrar = registrar;
    }

    // Spring tự động gọi hàm này đúng 1 lần sau khi toàn bộ các singleton bean đã được khởi tạo xong
    @Override
    public void afterSingletonsInstantiated() {
        // Quét toàn bộ @RequirePermission trong ứng dụng
        this.permissions = RequirePermissionScanner.scan(beanFactory);
        // Nếu service không khai báo quyền nào thì dừng luôn
        if (permissions.isEmpty()) {
            return;
        }

        // Tìm bean PermissionRegistrar hiện có (VD: bản đẩy Kafka hoặc bản gọi thẳng DB); trả về null nếu không có
        PermissionRegistrar target = registrar.getIfAvailable();
        if (target == null) {
            log.warn("{} permissions found but no PermissionRegistrar bean, skip registering", permissions.size());
            return;
        }

        // Tạo 1 thread nền duy nhất để thực hiện đồng bộ và lên lịch retry, tránh chặn luồng khởi động chính của app
        ScheduledExecutorService exec = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "permission-sync");
            // Đánh dấu là daemon thread để không giữ JVM sống nếu app cần tắt đột ngột
            t.setDaemon(true);
            return t;
        });

        // Lưu executor lại để hàm destroy() có thể dừng khi Spring context đóng
        scheduler.set(exec);
        // Kích hoạt lần đồng bộ đầu tiên (attempt = 1) ngay lập tức trên thread nền
        exec.execute(() -> tryRegister(exec, target, 1, INITIAL_RETRY_DELAY_SECONDS));
    }

    // Gọi registrar để gửi danh sách quyền; nếu thất bại thì tự lên lịch thử lại theo kiểu tăng gấp đôi thời gian chờ
    private void tryRegister(ScheduledExecutorService exec, PermissionRegistrar target, int attempt, long delaySeconds) {
        try {
            // Thực hiện đăng ký/gửi danh sách quyền (VD: publish lên Kafka)
            target.register(permissions);
            // Thành công -> đóng executor để giải phóng thread nền ngay lập tức
            exec.shutdown();
        } catch (Exception e) {
            log.warn("Permission sync attempt {} failed, retrying in {}s: {}", attempt, delaySeconds, e.getMessage());
            // Exponential backoff: lần chờ kế tiếp gấp đôi lần hiện tại (10s -> 20s -> 40s...) nhưng không vượt quá 300s
            long nextDelay = Math.min(delaySeconds * 2, MAX_RETRY_DELAY_SECONDS);
            // Chỉ lên lịch retry nếu executor chưa bị đóng (tránh lỗi RejectedExecutionException khi app đang shutdown)
            if (!exec.isShutdown()) {
                exec.schedule(() -> tryRegister(exec, target, attempt + 1, nextDelay),
                        delaySeconds, TimeUnit.SECONDS);
            }
        }
    }

    // Spring tự gọi khi ứng dụng tắt (graceful shutdown)
    @Override
    public void destroy() {
        // Lấy executor hiện tại và gán lại thành null một cách nguyên tử (atomic) để đảm bảo chỉ dọn dẹp đúng 1 lần
        ScheduledExecutorService exec = scheduler.getAndSet(null);
        if (exec != null) {
            // Hủy ngay lập tức mọi tác vụ retry đang chờ và ngắt thread nền nếu đang chạy
            exec.shutdownNow();
        }
    }
}