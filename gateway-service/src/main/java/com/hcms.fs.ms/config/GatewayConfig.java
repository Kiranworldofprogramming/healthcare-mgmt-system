package com.hcms.fs.ms.config;

import com.hcms.fs.ms.filter.AuthenticationFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.GatewayFilterSpec;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.cloud.gateway.route.builder.UriSpec;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

/**
 * Sends each path to its service. Every route needs a login token, except sign-in, sign-up and the home
 * page's questions to the hospital guide.
 */
@Configuration
public class GatewayConfig {

    @Bean
    public RouteLocator routes(
            RouteLocatorBuilder builder,
            AuthenticationFilter authentication,
            @Value("${services.auth}") String auth,
            @Value("${services.doctor}") String doctor,
            @Value("${services.patient}") String patient,
            @Value("${services.appointment}") String appointment,
            @Value("${services.payment}") String payment,
            @Value("${services.pharmacy}") String pharmacy,
            @Value("${services.ai}") String ai,
            @Value("${services.rag}") String rag,
            @Value("${services.data}") String data) {
        // auth-service checks its own requests, because people call it before they have a token.
        GatewayFilter open = (exchange, chain) -> chain.filter(exchange);

        var routes = builder.routes();
        add(routes, "auth", "/api/auth/**", auth, open);
        add(routes, "doctor", "/api/v1/doctor/**", doctor, authentication);
        add(routes, "patient", "/api/v1/patient/**", patient, authentication);
        add(routes, "appointment", "/api/v1/appointments/**", appointment, authentication);
        add(routes, "payment", "/api/v1/payments/**", payment, authentication);
        add(routes, "pharmacy", "/api/v1/pharmacy/**", pharmacy, authentication);
        add(routes, "ai", "/api/v1/ai/**", ai, authentication);
        // Before the rest of the guide, which needs a token. rag-service limits these questions itself.
        routes.route("rag-visitors", r -> r.path("/api/v1/rag/visitors/ask").and().method(HttpMethod.POST)
                .filters(f -> filters(f, "rag", open))
                .uri(rag));
        add(routes, "rag", "/api/v1/rag/**", rag, authentication);
        add(routes, "data", "/api/v1/data/**", data, authentication);
        return routes.build();
    }

    private static void add(
            RouteLocatorBuilder.Builder routes, String name, String path, String uri, GatewayFilter access) {
        routes.route(name + "-service", r -> r.path(path)
                .filters(f -> filters(f, name, access))
                .uri(uri));
    }

    private static UriSpec filters(GatewayFilterSpec f, String name, GatewayFilter access) {
        return f.filter(access)
                // The services add these headers too, and browsers refuse duplicates.
                .dedupeResponseHeader(
                        "Access-Control-Allow-Origin Access-Control-Allow-Credentials", "RETAIN_FIRST")
                .circuitBreaker(c -> c.setName(name).setFallbackUri("forward:/fallback/" + name));
    }
}
