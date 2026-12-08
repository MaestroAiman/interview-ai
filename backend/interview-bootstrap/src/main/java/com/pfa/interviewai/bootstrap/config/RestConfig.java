package com.pfa.interviewai.bootstrap.config;

import com.pfa.interviewai.adapter.in.rest.RestSettings;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Réglages de l'adaptateur REST, tirés de InterviewProperties (l'adaptateur ne lit pas la configuration). */
@Configuration(proxyBeanMethods = false)
public class RestConfig {

    @Bean
    RestSettings restSettings(InterviewProperties props) {
        var security = props.security();
        var cookie = security.cookie();
        return new RestSettings(
                new RestSettings.Cookie(cookie.name(), cookie.path(), cookie.sameSite(), cookie.secure(),
                        cookie.maxAge()),
                security.metricsToken());
    }

    /** En-tête de docs/openapi.yaml (ADR-15) ; n'est servi que si springdoc est activé (jamais en production). */
    @Bean
    OpenAPI interviewAiOpenApi() {
        return new OpenAPI()
                .info(new Info().title("Interview AI API").version("2.0")
                        .description("Contrat REST du backend Spring Boot, identique à l'application JEE pour "
                                + "Android. JWT par en-tête Bearer (Android) ou cookie HttpOnly (web, avec "
                                + "X-Requested-With: XMLHttpRequest sur les écritures)."))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
