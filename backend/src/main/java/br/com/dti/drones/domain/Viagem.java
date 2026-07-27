package br.com.dti.drones.domain;

import java.util.List;
import java.util.Objects;

public record Viagem(long id, long droneId, List<Pedido> pedidos, double pesoTotalKg, double distanciaTotalKm,
                     RotaViagem rota) {

    public Viagem {
        if (id <= 0 || droneId <= 0) {
            throw new IllegalArgumentException("ids da viagem e do drone devem ser maiores que zero");
        }
        pedidos = List.copyOf(Objects.requireNonNull(pedidos, "pedidos são obrigatórios"));
        if (pedidos.isEmpty()) {
            throw new IllegalArgumentException("viagem deve possuir ao menos um pedido");
        }
        if (!Double.isFinite(pesoTotalKg) || pesoTotalKg <= 0 || !Double.isFinite(distanciaTotalKm) || distanciaTotalKm < 0) {
            throw new IllegalArgumentException("totais da viagem são inválidos");
        }
        rota = Objects.requireNonNull(rota, "rota é obrigatória");
        if (Math.abs(rota.distanciaTotalKm() - distanciaTotalKm) > 1e-9) {
            throw new IllegalArgumentException("distância total deve corresponder à rota");
        }
    }

    public Viagem(long id, long droneId, List<Pedido> pedidos, double pesoTotalKg, double distanciaTotalKm) {
        this(id, droneId, pedidos, pesoTotalKg, distanciaTotalKm, RotaViagem.direta(pedidos));
    }

    public Viagem comPedidos(List<Pedido> novosPedidos) {
        return new Viagem(id, droneId, novosPedidos, pesoTotalKg, distanciaTotalKm, rota);
    }
}
