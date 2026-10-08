package com.example.ecommerce.config;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.UUID;
@Component @Order(org.springframework.core.Ordered.HIGHEST_PRECEDENCE)
public class RequestTraceFilter extends OncePerRequestFilter {
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain) throws ServletException,IOException {
        String supplied=request.getHeader("X-Trace-Id");
        String trace=supplied!=null && supplied.matches("[A-Za-z0-9-]{1,64}")?supplied:UUID.randomUUID().toString();
        String previous=MDC.get("traceId");
        try { MDC.put("traceId",trace); response.setHeader("X-Trace-Id",trace); chain.doFilter(request,response); }
        finally { if(previous==null) MDC.remove("traceId"); else MDC.put("traceId",previous); }
    }
}
