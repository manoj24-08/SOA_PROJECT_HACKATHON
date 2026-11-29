package com.quickcart.product.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Diagnostic filter that attaches instance identification headers (X-Instance-Id, X-Instance-Port)
 * to HTTP responses. This enables transparent verification of Spring Cloud LoadBalancer
 * round-robin / dynamic instance selection across multiple running Product Service instances.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class InstanceIdentifierFilter extends OncePerRequestFilter {

    @Value("${eureka.instance.instance-id:${spring.application.name}:${server.port:8082}}")
    private String instanceId;

    @Value("${server.port:8082}")
    private String serverPort;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        response.addHeader("X-Instance-Id", instanceId != null ? instanceId : "product-service:" + serverPort);
        response.addHeader("X-Instance-Port", serverPort);
        filterChain.doFilter(request, response);
    }
}
