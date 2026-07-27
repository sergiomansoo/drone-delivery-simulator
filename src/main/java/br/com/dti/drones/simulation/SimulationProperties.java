package br.com.dti.drones.simulation;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "simulacao")
public record SimulationProperties(
        @Min(1) long carregamentoSegundos,
        @Min(1) long entregaSegundos,
        @DecimalMin(value = "0.001") double velocidadeKmPorSegundo,
        @DecimalMin(value = "0.001") double recargaPercentualPorSegundo) {

    public SimulationProperties(long carregamentoSegundos, long entregaSegundos, double velocidadeKmPorSegundo) {
        this(carregamentoSegundos, entregaSegundos, velocidadeKmPorSegundo, 10.0);
    }

    public Duration carregamento() {
        return Duration.ofSeconds(carregamentoSegundos);
    }

    public Duration entrega() {
        return Duration.ofSeconds(entregaSegundos);
    }

    public Duration voo(double distanciaKm) {
        long millis = Math.max(1L, Math.round(distanciaKm / velocidadeKmPorSegundo * 1_000));
        return Duration.ofMillis(millis);
    }

    public Duration recarga(double percentualFaltante) {
        long millis = Math.max(1L, Math.round(percentualFaltante / recargaPercentualPorSegundo * 1_000));
        return Duration.ofMillis(millis);
    }
}
