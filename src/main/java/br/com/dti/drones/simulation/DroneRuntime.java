package br.com.dti.drones.simulation;

import br.com.dti.drones.domain.EstadoDrone;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public record DroneRuntime(long droneId, EstadoDrone estado, Long viagemAtualId,
                           int indicePedidoAtual, Long pedidoAtualId,
                           Instant proximaTransicaoEm, long viagensConcluidas,
                           List<Long> viagensPendentes) {

    public DroneRuntime {
        if (droneId <= 0) {
            throw new IllegalArgumentException("id do drone deve ser maior que zero");
        }
        estado = Objects.requireNonNull(estado, "estado é obrigatório");
        if (indicePedidoAtual < 0 || viagensConcluidas < 0) {
            throw new IllegalArgumentException("índices e contadores não podem ser negativos");
        }
        viagensPendentes = List.copyOf(Objects.requireNonNull(viagensPendentes, "fila é obrigatória"));
    }

    public static DroneRuntime idle(long droneId) {
        return new DroneRuntime(droneId, EstadoDrone.IDLE, null, 0, null, null, 0, List.of());
    }

    public DroneRuntime comViagensAdicionadas(List<Long> viagemIds) {
        List<Long> fila = new ArrayList<>(viagensPendentes);
        fila.addAll(viagemIds);
        return new DroneRuntime(droneId, estado, viagemAtualId, indicePedidoAtual,
                pedidoAtualId, proximaTransicaoEm, viagensConcluidas, fila);
    }
}
