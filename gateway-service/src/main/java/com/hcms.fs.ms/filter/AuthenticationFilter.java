package com.hcms.fs.ms.filter;

import com.hcms.fs.ms.config.AccessRules;
import com.hcms.fs.ms.config.JwtUtil;
import io.jsonwebtoken.Claims;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

/** Lets a request through only with a valid login token whose role may make it. */
@Component
public class AuthenticationFilter implements GatewayFilter {

    private static final String BEARER = "Bearer ";

    private final JwtUtil jwtUtil;
    private final AccessRules rules;

    public AuthenticationFilter(JwtUtil jwtUtil, AccessRules rules) {
        this.jwtUtil = jwtUtil;
        this.rules = rules;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String header = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        Optional<Claims> claims = header != null && header.startsWith(BEARER)
                ? jwtUtil.read(header.substring(BEARER.length()))
                : Optional.empty();
        if (claims.isEmpty()) {
            return refuse(exchange, HttpStatus.UNAUTHORIZED, "Your session has ended. Sign in again.");
        }
        String role = claims.get().get("role", String.class);
        String email = claims.get().get("email", String.class);
        if (!rules.allows(request.getMethod(), request.getPath().pathWithinApplication(), role, email)) {
            return refuse(exchange, HttpStatus.FORBIDDEN, "You do not have access to this");
        }
        return chain.filter(exchange);
    }

    private static Mono<Void> refuse(ServerWebExchange exchange, HttpStatus status, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        byte[] body = ("{\"message\":\"" + message + "\"}").getBytes(StandardCharsets.UTF_8);
        return response.writeWith(Mono.just(response.bufferFactory().wrap(body)));
    }
}
