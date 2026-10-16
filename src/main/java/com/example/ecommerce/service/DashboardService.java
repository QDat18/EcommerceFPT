package com.example.ecommerce.service;

import com.example.ecommerce.config.DashboardDemoProperties;
import com.example.ecommerce.exception.BusinessRuleException;
import com.example.ecommerce.repository.DashboardRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.*;
import org.springframework.core.env.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;

@Service
@Slf4j
public class DashboardService {

    private final DashboardRepository data;
    private final Executor executor;
    private final Environment environment;
    private final DashboardDemoProperties demo;
    private final Duration timeout;

    public DashboardService(DashboardRepository data, @Qualifier("dashboardExecutor") Executor executor, Environment environment,
            DashboardDemoProperties demo, @Value("${app.dashboard.part-timeout:1500ms}") Duration timeout) {
        this.data = data;
        this.executor = executor;
        this.environment = environment;
        this.demo = demo;
        this.timeout = timeout;
    }

    public Map<String, Object> get(LocalDate date, String mode) {
        return get(date, mode, null);
    }

    public Map<String, Object> get(LocalDate date, String mode, Long userId) {
        long started = System.nanoTime();
        boolean isDemo = environment.acceptsProfiles(Profiles.of("demo"));
        if (!"parallel".equals(mode) && !(isDemo && "sequential".equals(mode))) {
            throw new BusinessRuleException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "mode không hợp lệ");
        }
        LinkedHashMap<String, Supplier<Object>> jobs = new LinkedHashMap<>();
        jobs.put("revenueToday", () -> userId == null ? data.revenueToday(date) : data.revenueTodayForPO(date, userId));
        jobs.put("orderCountByStatus", () -> userId == null ? data.orderCountByStatus() : data.orderCountByStatusForPO(userId));
        jobs.put("top5Products", () -> userId == null ? data.top5Products(date) : data.top5ProductsForPO(date, userId));
        jobs.put("lowStockProducts", () -> userId == null ? data.lowStockProducts() : data.lowStockProductsForPO(userId));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("date", date);
        List<String> failed = new ArrayList<>();
        Map<String, CompletableFuture<Object>> futures = new LinkedHashMap<>();
        try {
            for (var job : jobs.entrySet()) {
                CompletableFuture<Object> future = CompletableFuture.supplyAsync(() -> runPart(job.getKey(), job.getValue(), isDemo), executor)
                        .orTimeout(timeout.toMillis(), TimeUnit.MILLISECONDS);
                futures.put(job.getKey(), future);
                if ("sequential".equals(mode)) {
                    collect(job.getKey(), future, result, failed);
                }
            }
        } catch (RejectedExecutionException ex) {
            futures.values().forEach(f -> f.cancel(true));
            throw new BusinessRuleException(HttpStatus.SERVICE_UNAVAILABLE, "DASHBOARD_BUSY", "Dashboard đang bận");
        }
        if (!"sequential".equals(mode)) {
            futures.forEach((name, future) -> collect(name, future, result, failed));
        }
        result.put("partial", !failed.isEmpty());
        result.put("failedParts", failed);
        long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
        result.put("elapsedMs", elapsed);
        log.info("Dashboard request elapsedMs={} failedParts={}", elapsed, failed);
        return result;
    }

    private Object runPart(String name, Supplier<Object> job, boolean isDemo) {
        long started = System.nanoTime();
        try {
            if (isDemo) {
                Duration delay = demo.getDelay().getOrDefault(name, Duration.ZERO);
                if (!delay.isZero()) {
                    Thread.sleep(delay.toMillis());
                }
                if (demo.getFail().contains(name)) {
                    throw new IllegalStateException("Demo part failure");
                }
            }
            return job.get();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new CompletionException(ex);
        } catch (RuntimeException ex) {
            log.error("Dashboard part {} failed", name, ex);
            throw ex;
        } finally {
            log.info("Dashboard part={} elapsedMs={}", name, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
        }
    }

    private void collect(String name, CompletableFuture<Object> future, Map<String, Object> result, List<String> failed) {
        try {
            result.put(name, future.join());
        } catch (CompletionException | CancellationException ex) {
            result.put(name, null);
            failed.add(name);
            log.error("Dashboard part {} unavailable: {}", name, ex.getClass().getSimpleName());
        }
    }
}
