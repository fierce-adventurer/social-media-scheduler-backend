package com.fierceadventurer.apigateway;

import com.fierceadventurer.apigateway.filters.CorrelationIdFilter;
import com.fierceadventurer.apigateway.filters.LoggingGlobalFilter;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class GatewayFiltersTest {
    @Test
    void correlationFilterPreservesIncomingIdOnRequestAndResponse() {
        var exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/health").header("X-Correlation-Id", "trace-123").build());
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = request -> {
            forwarded.set(request);
            return Mono.empty();
        };

        new CorrelationIdFilter().correlationIdInjector().filter(exchange, chain).block();

        assertEquals("trace-123", forwarded.get().getRequest().getHeaders().getFirst("X-Correlation-Id"));
        assertEquals("trace-123", exchange.getResponse().getHeaders().getFirst("X-Correlation-Id"));
    }

    @Test
    void correlationFilterGeneratesIdWhenRequestDoesNotHaveOne() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/health").build());
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = request -> {
            forwarded.set(request);
            return Mono.empty();
        };

        new CorrelationIdFilter().correlationIdInjector().filter(exchange, chain).block();

        String correlationId = forwarded.get().getRequest().getHeaders().getFirst("X-Correlation-Id");
        assertNotNull(correlationId);
        assertDoesNotThrow(() -> UUID.fromString(correlationId));
        assertEquals(correlationId, exchange.getResponse().getHeaders().getFirst("X-Correlation-Id"));
    }

    @Test
    void loggingFilterCompletesDownstreamRequest() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/health").build());
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = request -> {
            forwarded.set(request);
            return Mono.empty();
        };

        new LoggingGlobalFilter().logRequest().filter(exchange, chain).block();

        assertSame(exchange, forwarded.get());
    }
}
