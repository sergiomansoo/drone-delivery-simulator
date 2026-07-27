package br.com.dti.drones.simulation;

import java.time.Instant;
import java.util.List;

public record SimulationSnapshot(Instant consultadoEm, List<DroneRuntime> drones) {
    public SimulationSnapshot {
        drones = List.copyOf(drones);
    }
}
