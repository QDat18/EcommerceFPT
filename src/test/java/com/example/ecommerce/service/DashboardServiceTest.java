package com.example.ecommerce.service;

import com.example.ecommerce.config.*;
import com.example.ecommerce.exception.BusinessRuleException;
import com.example.ecommerce.repository.DashboardRepository;
import org.junit.jupiter.api.*;
import org.slf4j.MDC;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class DashboardServiceTest {
    private final DashboardRepository data=mock(DashboardRepository.class);
    private final DashboardDemoProperties demo=new DashboardDemoProperties();
    private final MockEnvironment environment=new MockEnvironment();
    private ThreadPoolTaskExecutor executor;
    private DashboardService service;
    private final LocalDate date=LocalDate.parse("2026-10-07");
    @BeforeEach void setup() {
        executor=new DashboardExecutorConfig().dashboardExecutor(4,4,50); executor.initialize();
        environment.setActiveProfiles("demo");
        service=new DashboardService(data,executor,environment,demo,Duration.ofMillis(1500));
        when(data.revenueToday(any())).thenReturn(BigDecimal.TEN);
        when(data.orderCountByStatus()).thenReturn(Map.of("PAID",2L));
        when(data.top5Products(any())).thenReturn(List.of()); when(data.lowStockProducts()).thenReturn(List.of());
    }
    @AfterEach void cleanup() { executor.shutdown(); MDC.clear(); }
    @Test void parallelRunsFourPartsInHalfSecondAndSequentialTakesTwoSeconds() {
        for(String part:List.of("revenueToday","orderCountByStatus","top5Products","lowStockProducts")) demo.getDelay().put(part,Duration.ofMillis(500));
        var sequential=service.get(date,"sequential"); var parallel=service.get(date,"parallel");
        assertTrue((Long)sequential.get("elapsedMs")>=2000);
        assertTrue((Long)parallel.get("elapsedMs")<1000,parallel.toString());
        assertEquals(false,parallel.get("partial"));
    }
    @Test void timeoutAndFailurePreserveOtherPartsAndDeadline() {
        demo.getDelay().put("top5Products",Duration.ofSeconds(3)); demo.getFail().add("lowStockProducts");
        var response=service.get(date,"parallel");
        assertTrue((Long)response.get("elapsedMs")<=2000,response.toString());
        assertEquals(true,response.get("partial")); assertEquals(List.of("top5Products","lowStockProducts"),response.get("failedParts"));
        assertNull(response.get("top5Products")); assertNull(response.get("lowStockProducts"));
        assertNotNull(response.get("revenueToday")); assertNotNull(response.get("orderCountByStatus"));
    }
    @Test void taskDecoratorCarriesTraceIdToAllFourParts() {
        List<String> traces=new CopyOnWriteArrayList<>();
        when(data.revenueToday(any())).thenAnswer(i->{traces.add(MDC.get("traceId")); return BigDecimal.TEN;});
        when(data.orderCountByStatus()).thenAnswer(i->{traces.add(MDC.get("traceId")); return Map.of();});
        when(data.top5Products(any())).thenAnswer(i->{traces.add(MDC.get("traceId")); return List.of();});
        when(data.lowStockProducts()).thenAnswer(i->{traces.add(MDC.get("traceId")); return List.of();});
        MDC.put("traceId","request-test"); service.get(date,"parallel");
        assertEquals(4,traces.size()); assertTrue(traces.stream().allMatch("request-test"::equals));
        assertEquals("request-test",MDC.get("traceId"));
    }
    @Test void rejectedExecutorReturnsBusyAndSequentialIsDemoOnly() {
        DashboardService busy=new DashboardService(data,job->{throw new RejectedExecutionException();},environment,demo,Duration.ofMillis(1500));
        assertEquals("DASHBOARD_BUSY",assertThrows(BusinessRuleException.class,()->busy.get(date,"parallel")).getCode());
        environment.setActiveProfiles("production");
        assertEquals("VALIDATION_ERROR",assertThrows(BusinessRuleException.class,()->service.get(date,"sequential")).getCode());
    }
    @Test void sixtyConcurrentRequestsStayBoundedAndExecutorRecovers() throws Exception {
        for(String part:List.of("revenueToday","orderCountByStatus","top5Products","lowStockProducts")) demo.getDelay().put(part,Duration.ofMillis(500));
        CountDownLatch start=new CountDownLatch(1);
        try(ExecutorService callers=Executors.newFixedThreadPool(60)) {
            List<Future<Boolean>> requests=new ArrayList<>();
            for(int i=0;i<60;i++) requests.add(callers.submit(()->{
                start.await(); long begin=System.nanoTime();
                try { service.get(date,"parallel"); }
                catch(BusinessRuleException ex) { assertEquals("DASHBOARD_BUSY",ex.getCode()); }
                return TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-begin)<=2000;
            }));
            start.countDown(); for(var request:requests) assertTrue(request.get(4,TimeUnit.SECONDS));
        }
        demo.getDelay().clear();
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);
        while(executor.getActiveCount()>0 && System.nanoTime()<deadline) Thread.sleep(20);
        assertEquals(false,service.get(date,"parallel").get("partial"));
    }
}
