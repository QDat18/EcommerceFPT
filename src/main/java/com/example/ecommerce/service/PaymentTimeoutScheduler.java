package com.example.ecommerce.service;
import com.example.ecommerce.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.Instant;
@Component @RequiredArgsConstructor @Slf4j
public class PaymentTimeoutScheduler {
    private final PaymentRepository payments;
    private final PaymentService service;
    @Scheduled(fixedDelay=60000)
    public void expirePayments() {
        for(Long id:payments.findExpired(Instant.now(),PageRequest.of(0,100))) {
            try { service.expire(id); } catch(Exception ex) { log.error("Cannot expire payment {}",id,ex); }
        }
    }
}
