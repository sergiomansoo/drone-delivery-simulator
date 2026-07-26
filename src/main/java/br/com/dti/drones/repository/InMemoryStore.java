package br.com.dti.drones.repository;

import br.com.dti.drones.domain.Drone;
import br.com.dti.drones.domain.Pedido;
import br.com.dti.drones.domain.Planejamento;
import br.com.dti.drones.domain.StatusPedido;
import br.com.dti.drones.domain.Viagem;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;

@Repository
public class InMemoryStore {
    private final AtomicLong droneIds = new AtomicLong();
    private final AtomicLong pedidoIds = new AtomicLong();
    private final AtomicLong viagemIds = new AtomicLong();
    private final AtomicLong planejamentoIds = new AtomicLong();
    private final ConcurrentMap<Long, Drone> drones = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, Pedido> pedidos = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, Planejamento> planejamentos = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, Viagem> viagens = new ConcurrentHashMap<>();
    private final ReentrantLock planningLock = new ReentrantLock();

    public long nextDroneId() { return droneIds.incrementAndGet(); }
    public long nextPedidoId() { return pedidoIds.incrementAndGet(); }
    public long nextViagemId() { return viagemIds.incrementAndGet(); }
    public long nextPlanejamentoId() { return planejamentoIds.incrementAndGet(); }
    public ReentrantLock planningLock() { return planningLock; }

    public Drone save(Drone drone) {
        drones.put(drone.id(), drone);
        return drone;
    }

    public Pedido save(Pedido pedido) {
        pedidos.put(pedido.id(), pedido);
        return pedido;
    }

    public List<Drone> drones() {
        return drones.values().stream().sorted(Comparator.comparingLong(Drone::id)).toList();
    }

    public List<Pedido> pedidos() {
        return pedidos.values().stream().sorted(Comparator.comparingLong(Pedido::id)).toList();
    }

    public List<Pedido> pendingSnapshot() {
        return pedidos.values().stream()
                .filter(pedido -> pedido.status() == StatusPedido.PENDENTE)
                .sorted(Comparator.comparingLong(Pedido::id))
                .toList();
    }

    public synchronized Planejamento publish(Planejamento planejamento) {
        planejamento.viagens().forEach(viagem -> viagem.pedidos().forEach(pedido -> pedidos.computeIfPresent(
                pedido.id(), (id, existing) -> existing.status() == StatusPedido.PENDENTE ? existing.planejado() : existing)));
        planejamentos.put(planejamento.id(), planejamento);
        planejamento.viagens().forEach(viagem -> viagens.put(viagem.id(), viagem));
        return planejamento;
    }

    public Optional<Drone> findDrone(long id) {
        return Optional.ofNullable(drones.get(id));
    }

    public Optional<Viagem> findViagem(long id) {
        return Optional.ofNullable(viagens.get(id));
    }

    public Pedido marcarEmEntrega(long pedidoId) {
        return pedidos.compute(pedidoId, (id, pedido) -> {
            if (pedido == null) {
                throw new IllegalArgumentException("pedido não encontrado");
            }
            return pedido.emEntrega();
        });
    }

    public Pedido marcarEntregue(long pedidoId) {
        return pedidos.compute(pedidoId, (id, pedido) -> {
            if (pedido == null) {
                throw new IllegalArgumentException("pedido não encontrado");
            }
            return pedido.entregue();
        });
    }

    public Optional<Planejamento> findPlanejamento(long id) {
        return Optional.ofNullable(planejamentos.get(id));
    }

    public List<Long> viagemIdsDoDrone(long droneId) {
        return planejamentos.values().stream()
                .sorted(Comparator.comparingLong(Planejamento::id))
                .flatMap(planejamento -> planejamento.filasPorDrone().getOrDefault(droneId, List.of()).stream())
                .toList();
    }
}
