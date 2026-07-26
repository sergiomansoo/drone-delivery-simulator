package br.com.dti.drones.simulation;

import java.time.Duration;

public interface SimulationScheduler {
    void schedule(Duration atraso, Runnable acao);
}
