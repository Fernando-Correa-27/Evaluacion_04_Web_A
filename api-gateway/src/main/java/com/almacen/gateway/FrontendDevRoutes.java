package com.almacen.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration(proxyBeanMethods = false)
@Profile("dev")
public class FrontendDevRoutes {
    @Bean
    RouteLocator frontendLocal(RouteLocatorBuilder builder, @Value("${FRONTEND_URL:http://localhost:5173}") String url) {
        return builder.routes()
                .route("frontend-local", route -> route
                        .order(100)
                        .path("/**")
                        .and()
                        .not(predicate -> predicate.path("/api/**"))
                        .uri(url))
                .build();
    }
}
