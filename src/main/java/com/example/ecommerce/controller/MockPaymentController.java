package com.example.ecommerce.controller;
import com.example.ecommerce.dto.request.order.PaymentCallbackRequest;
import com.example.ecommerce.service.*;
import com.example.ecommerce.repository.PaymentRepository;
import com.example.ecommerce.exception.*;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController @Profile("demo") @RequiredArgsConstructor
public class MockPaymentController {
    private final PaymentRepository payments;
    private final PaymentSignatureService signatures;
    private final PaymentService service;
    @GetMapping("/mock-payment/payments/{id}")
    public Map<String,Object> page(@PathVariable Long id) {
        var payment=payments.findById(id).orElseThrow(()->new ResourceNotFoundException("Không tìm thấy payment"));
        return Map.of("paymentId",id,"amount",payment.getAmount(),"status",payment.getStatus(),"completeUrl","/mock-payment/payments/"+id+"/complete?result=SUCCESS");
    }
    @PostMapping("/mock-payment/payments/{id}/complete")
    public Map<String,String> complete(@PathVariable Long id,@RequestParam String result) {
        if(!"SUCCESS".equals(result) && !"FAILED".equals(result)) throw new BusinessRuleException(HttpStatus.BAD_REQUEST,"VALIDATION_ERROR","result phải là SUCCESS hoặc FAILED");
        Long orderId=payments.findOrderId(id).orElseThrow(()->new ResourceNotFoundException("Không tìm thấy payment"));
        var payment=payments.findById(id).orElseThrow();
        service.callback(new PaymentCallbackRequest(id,orderId,payment.getAmount(),result,signatures.sign(id,orderId,payment.getAmount(),result)));
        return Map.of("status","OK");
    }
}
