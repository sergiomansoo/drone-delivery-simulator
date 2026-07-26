package br.com.dti.drones.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    OpenAPI droneOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Simulador de Encomendas em Drone")
                .version("1.0.0")
                .description("API REST em memória. O planejamento usa uma heurística Best Fit Decreasing com inserção mais barata: tenta reduzir viagens, mas não garante o mínimo global."));
    }
}
