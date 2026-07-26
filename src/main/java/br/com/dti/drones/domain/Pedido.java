package br.com.dti.drones.domain;

import java.util.Objects;

public record Pedido(long id, Point destino, double pesoKg, Prioridade prioridade, StatusPedido status) {

    public Pedido {
        if (id <= 0) {
            throw new IllegalArgumentException("id deve ser maior que zero");
        }
        destino = Objects.requireNonNull(destino, "destino é obrigatório");
        if (!Double.isFinite(pesoKg) || pesoKg <= 0) {
            throw new IllegalArgumentException("pesoKg deve ser finito e maior que zero");
        }
        prioridade = Objects.requireNonNull(prioridade, "prioridade é obrigatória");
        status = Objects.requireNonNull(status, "status é obrigatório");
    }

    public Pedido planejado() {
        return new Pedido(id, destino, pesoKg, prioridade, StatusPedido.PLANEJADO);
    }
}
