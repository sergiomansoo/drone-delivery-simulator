package br.com.dti.drones.simulation;

import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Component
public class SpringSimulationScheduler implements SimulationScheduler {
    private final ThreadPoolTaskScheduler executor;
    private final Clock clock;

    public SpringSimulationScheduler(ThreadPoolTaskScheduler executor, Clock clock) {
        this.executor = executor;
        this.clock = clock;
    }

    @Override
    public void schedule(Duration atraso, Runnable acao) {
        executor.schedule(acao, Instant.now(clock).plus(atraso));
    }
}
