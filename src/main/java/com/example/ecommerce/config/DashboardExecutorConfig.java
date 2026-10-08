package com.example.ecommerce.config;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import java.util.Map;
@Configuration
public class DashboardExecutorConfig {
    @Bean("dashboardExecutor")
    public ThreadPoolTaskExecutor dashboardExecutor(@Value("${app.executors.dashboard.core-size:4}") int core,
            @Value("${app.executors.dashboard.max-size:4}") int max,@Value("${app.executors.dashboard.queue-capacity:50}") int capacity) {
        ThreadPoolTaskExecutor executor=new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(core); executor.setMaxPoolSize(max); executor.setQueueCapacity(capacity);
        executor.setThreadNamePrefix("dashboard-");
        executor.setTaskDecorator(task->{
            Map<String,String> context=MDC.getCopyOfContextMap();
            return ()->{
                Map<String,String> previous=MDC.getCopyOfContextMap();
                try { if(context==null) MDC.clear(); else MDC.setContextMap(context); task.run(); }
                finally { if(previous==null) MDC.clear(); else MDC.setContextMap(previous); }
            };
        });
        executor.setAwaitTerminationSeconds(5); executor.setWaitForTasksToCompleteOnShutdown(false);
        return executor;
    }
}
