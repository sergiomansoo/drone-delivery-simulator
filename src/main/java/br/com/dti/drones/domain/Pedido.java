package br.com.dti.drones.domain;

import java.time.Instant;
import java.util.Objects;

public record Pedido(long id, Point destino, double pesoKg, Prioridade prioridade, StatusPedido status,
                     Instant criadoEm) {

    public Pedido(long id, Point destino, double pesoKg, Prioridade prioridade, StatusPedido status) {
        this(id, destino, pesoKg, prioridade, status, Instant.now());
    }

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
        criadoEm = Objects.requireNonNull(criadoEm, "criadoEm é obrigatório");
    }

    public Pedido planejado() {
        return new Pedido(id, destino, pesoKg, prioridade, StatusPedido.PLANEJADO, criadoEm);
    }

    public Pedido emEntrega() {
        if (status != StatusPedido.PLANEJADO) {
            throw new IllegalStateException("pedido deve estar planejado antes de entrar em entrega");
        }
        return new Pedido(id, destino, pesoKg, prioridade, StatusPedido.EM_ENTREGA, criadoEm);
    }

    public Pedido entregue() {
        if (status != StatusPedido.EM_ENTREGA) {
            throw new IllegalStateException("pedido deve estar em entrega antes de ser concluído");
        }
        return new Pedido(id, destino, pesoKg, prioridade, StatusPedido.ENTREGUE, criadoEm);
    }
}
