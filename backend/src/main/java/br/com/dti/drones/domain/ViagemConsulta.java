package br.com.dti.drones.domain;

import java.util.List;
import java.util.Objects;

public record ViagemConsulta(Viagem viagem, List<Pedido> pedidos, StatusViagem status,
                             double bateriaNecessariaPercentual, double tempoEstimadoEntrega,
                             double tempoCicloCompleto) {

    public ViagemConsulta {
        viagem = Objects.requireNonNull(viagem, "viagem é obrigatória");
        pedidos = List.copyOf(Objects.requireNonNull(pedidos, "pedidos são obrigatórios"));
        status = Objects.requireNonNull(status, "status é obrigatório");
        if (!Double.isFinite(bateriaNecessariaPercentual) || bateriaNecessariaPercentual < 0.0) {
            throw new IllegalArgumentException("bateria necessária deve ser finita e não negativa");
        }
        if (!Double.isFinite(tempoEstimadoEntrega) || tempoEstimadoEntrega < 0.0) {
            throw new IllegalArgumentException("tempo estimado de entrega deve ser finito e não negativo");
        }
        if (!Double.isFinite(tempoCicloCompleto) || tempoCicloCompleto < tempoEstimadoEntrega) {
            throw new IllegalArgumentException("tempo de ciclo deve ser finito e não menor que a entrega");
        }
    }
}
