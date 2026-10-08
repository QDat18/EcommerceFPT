package com.example.ecommerce.config;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import java.time.Duration;
import java.util.*;
@Component @ConfigurationProperties(prefix="app.demo.dashboard") @Data
public class DashboardDemoProperties {
    private Map<String,Duration> delay=new HashMap<>();
    private List<String> fail=new ArrayList<>();
}
