package br.com.dti.drones.domain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

public record Planejamento(long id, List<Long> pedidosConsiderados, List<Viagem> viagens,
                           Map<Long, List<Long>> filasPorDrone) {

    public Planejamento {
        if (id <= 0) {
            throw new IllegalArgumentException("id deve ser maior que zero");
        }
        pedidosConsiderados = List.copyOf(Objects.requireNonNull(pedidosConsiderados, "lote é obrigatório"));
        viagens = List.copyOf(Objects.requireNonNull(viagens, "viagens são obrigatórias"));
        Map<Long, List<Long>> filas = new LinkedHashMap<>();
        Objects.requireNonNull(filasPorDrone, "filas são obrigatórias")
                .forEach((droneId, viagemIds) -> filas.put(droneId, List.copyOf(viagemIds)));
        filasPorDrone = Collections.unmodifiableMap(filas);
    }

    public Planejamento comPedidosPlanejados() {
        Map<Long, Pedido> planejados = viagens.stream()
                .flatMap(viagem -> viagem.pedidos().stream())
                .map(Pedido::planejado)
                .collect(Collectors.toMap(Pedido::id, Function.identity()));
        List<Viagem> viagensAtualizadas = viagens.stream()
                .map(viagem -> viagem.comPedidos(viagem.pedidos().stream().map(pedido -> planejados.get(pedido.id())).toList()))
                .toList();
        return new Planejamento(id, pedidosConsiderados, viagensAtualizadas, filasPorDrone);
    }
}
