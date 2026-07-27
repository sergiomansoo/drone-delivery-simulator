package br.com.dti.drones.simulation;

import br.com.dti.drones.algorithm.PlanningAlgorithm;
import br.com.dti.drones.domain.EstadoDrone;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public record DroneRuntime(long droneId, EstadoDrone estado, double bateriaPercentual, Long viagemAtualId,
                           int indicePedidoAtual, Long pedidoAtualId,
                           Instant proximaTransicaoEm, long viagensConcluidas,
                           List<Long> viagensPendentes) {

    public DroneRuntime {
        if (droneId <= 0) {
            throw new IllegalArgumentException("id do drone deve ser maior que zero");
        }
        estado = Objects.requireNonNull(estado, "estado é obrigatório");
        if (!Double.isFinite(bateriaPercentual)
                || bateriaPercentual < -PlanningAlgorithm.EPSILON
                || bateriaPercentual > 100.0 + PlanningAlgorithm.EPSILON) {
            throw new IllegalArgumentException("bateria deve estar entre 0 e 100");
        }
        bateriaPercentual = Math.max(0.0, Math.min(100.0, bateriaPercentual));
        if (indicePedidoAtual < 0 || viagensConcluidas < 0) {
            throw new IllegalArgumentException("índices e contadores não podem ser negativos");
        }
        viagensPendentes = List.copyOf(Objects.requireNonNull(viagensPendentes, "fila é obrigatória"));
    }

    public static DroneRuntime idle(long droneId) {
        return new DroneRuntime(droneId, EstadoDrone.IDLE, 100.0, null, 0, null, null, 0, List.of());
    }

    public DroneRuntime comViagensAdicionadas(List<Long> viagemIds) {
        List<Long> fila = new ArrayList<>(viagensPendentes);
        fila.addAll(viagemIds);
        return new DroneRuntime(droneId, estado, bateriaPercentual, viagemAtualId, indicePedidoAtual,
                pedidoAtualId, proximaTransicaoEm, viagensConcluidas, fila);
    }
}
