package br.com.dti.drones.simulation;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;

final class ManualSimulationScheduler implements SimulationScheduler {
    private final Deque<Runnable> tasks = new ArrayDeque<>();
    private Duration ultimoAtraso;

    @Override
    public void schedule(Duration atraso, Runnable acao) {
        ultimoAtraso = atraso;
        tasks.addLast(acao);
    }

    void runNext() {
        tasks.removeFirst().run();
    }

    int size() {
        return tasks.size();
    }

    Duration ultimoAtraso() {
        return ultimoAtraso;
    }
}
