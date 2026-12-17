package core.security.permission;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.SmartInitializingSingleton;

import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public final class PermissionCatalog implements SmartInitializingSingleton, DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(PermissionCatalog.class);
    private static final long INITIAL_RETRY_DELAY_SECONDS = 10;
    private static final long MAX_RETRY_DELAY_SECONDS = 300;

    private final ListableBeanFactory beanFactory;
    private final ObjectProvider<PermissionRegistrar> registrar;
    private final AtomicReference<ScheduledExecutorService> scheduler = new AtomicReference<>();
    private volatile List<String> codes = List.of();

    public PermissionCatalog(ListableBeanFactory beanFactory, ObjectProvider<PermissionRegistrar> registrar) {
        this.beanFactory = beanFactory;
        this.registrar = registrar;
    }

    public List<String> getCodes() {
        return codes;
    }

    @Override
    public void afterSingletonsInstantiated() {
        this.codes = RequirePermissionScanner.scan(beanFactory);
        if (codes.isEmpty()) {
            return;
        }
        PermissionRegistrar target = registrar.getIfAvailable();
        if (target == null) {
            log.warn("{} permissions found but no PermissionRegistrar bean, skip registering", codes.size());
            return;
        }
        ScheduledExecutorService exec = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "permission-sync");
            t.setDaemon(true);
            return t;
        });
        scheduler.set(exec);
        exec.execute(() -> tryRegister(exec, target, 1, INITIAL_RETRY_DELAY_SECONDS));
    }

    private void tryRegister(ScheduledExecutorService exec, PermissionRegistrar target, int attempt, long delaySeconds) {
        try {
            target.register(codes);
            exec.shutdown();
        } catch (Exception e) {
            log.warn("Permission sync attempt {} failed, retrying in {}s: {}", attempt, delaySeconds, e.getMessage());
            long nextDelay = Math.min(delaySeconds * 2, MAX_RETRY_DELAY_SECONDS);
            if (!exec.isShutdown()) {
                exec.schedule(() -> tryRegister(exec, target, attempt + 1, nextDelay),
                        delaySeconds, TimeUnit.SECONDS);
            }
        }
    }

    @Override
    public void destroy() {
        ScheduledExecutorService exec = scheduler.getAndSet(null);
        if (exec != null) {
            exec.shutdownNow();
        }
    }
}
