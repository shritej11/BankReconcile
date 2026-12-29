package com.bankreconcile.config;

import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.bankreconcile.controller.AuthController;
import com.bankreconcile.controller.HealthController;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.*;

@Configuration
public class OpenApiConfig {
    @Bean
    OpenAPI bankReconcileApi() {
        return new OpenAPI()
                .info(new Info().title("BankReconcile").version("v1")
                        .description("Sign in through /api/auth/login and paste the token into Authorize."))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP)
                                .scheme("bearer").bearerFormat("JWT")));
    }

    @Bean
    OperationCustomizer documentAuthentication() {
        return (operation, handler) -> {
            var controller = handler.getBeanType();
            if (controller != AuthController.class && controller != HealthController.class) {
                operation.addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
            }
            return operation;
        };
    }
}
