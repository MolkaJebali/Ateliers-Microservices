package com.awd.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * "Methode 1" de l'atelier : definir les routes dans une classe Java (RouteLocator).
 *
 * Deux variantes, activees par profil (a lancer avec --spring.profiles.active=...) :
 *  - java-static  : Partie 2, URI directes http://localhost:PORT (sans Eureka)
 *  - java-dynamic : Partie 3, URI lb://service (via Eureka + load balancing)
 *
 * Le profil par defaut ("dynamic") utilise la "Methode 2" : application-dynamic.properties.
 *
 * Les microservices exposent /api/candidates et /api/jobs ; la Gateway expose les chemins
 * demandes par l'enonce (/candidat/** et /jobs/**) et les reecrit vers les vrais chemins.
 */
@Configuration
public class GatewayRoutesConfig {

    private static final String CANDIDAT_REWRITE_FROM = "/candidat(?<segment>.*)";
    private static final String CANDIDAT_REWRITE_TO = "/api/candidates${segment}";
    private static final String JOB_REWRITE_FROM = "/jobs(?<segment>.*)";
    private static final String JOB_REWRITE_TO = "/api/jobs${segment}";

    @Bean
    @Profile("java-static")
    public RouteLocator staticRoutes(RouteLocatorBuilder builder) {
        return routes(builder, "http://localhost:8081", "http://localhost:8082");
    }

    @Bean
    @Profile("java-dynamic")
    public RouteLocator dynamicRoutes(RouteLocatorBuilder builder) {
        return routes(builder, "lb://candidat", "lb://job");
    }

    private RouteLocator routes(RouteLocatorBuilder builder, String candidatUri, String jobUri) {
        return builder.routes()
                // Documentation OpenAPI de chaque microservice (declaree AVANT les routes metier)
                .route("candidat-docs", r -> r.path("/candidat/v3/api-docs/**")
                        .filters(f -> f.rewritePath("/candidat/(?<segment>.*)", "/${segment}"))
                        .uri(candidatUri))
                .route("job-docs", r -> r.path("/jobs/v3/api-docs/**")
                        .filters(f -> f.rewritePath("/jobs/(?<segment>.*)", "/${segment}"))
                        .uri(jobUri))
                // Routes metier
                .route("Candidat", r -> r.path("/candidat", "/candidat/**")
                        .filters(f -> f.rewritePath(CANDIDAT_REWRITE_FROM, CANDIDAT_REWRITE_TO))
                        .uri(candidatUri))
                .route("Job", r -> r.path("/jobs", "/jobs/**")
                        .filters(f -> f.rewritePath(JOB_REWRITE_FROM, JOB_REWRITE_TO))
                        .uri(jobUri))
                // Chemins natifs des microservices (permet le "Try it out" de Swagger via la Gateway)
                .route("Candidat-native", r -> r.path("/api/candidates/**", "/api/addresses/**")
                        .uri(candidatUri))
                .route("Job-native", r -> r.path("/api/jobs/**", "/api/categories/**")
                        .uri(jobUri))
                .build();
    }
}
