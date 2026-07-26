package br.com.dti.drones.service;

import br.com.dti.drones.algorithm.PlanningAlgorithm;
import br.com.dti.drones.domain.Drone;
import br.com.dti.drones.domain.Pedido;
import br.com.dti.drones.domain.Planejamento;
import br.com.dti.drones.domain.Point;
import br.com.dti.drones.domain.Prioridade;
import br.com.dti.drones.domain.StatusPedido;
import br.com.dti.drones.exception.ApiException;
import br.com.dti.drones.repository.InMemoryStore;
import br.com.dti.drones.simulation.SimulationService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.locks.Lock;

@Service
public class DeliveryService {
    private final InMemoryStore store;
    private final SimulationService simulationService;
    private final PlanningAlgorithm algorithm = new PlanningAlgorithm();

    public DeliveryService(InMemoryStore store, SimulationService simulationService) {
        this.store = store;
        this.simulationService = simulationService;
    }

    public Drone criarDrone(double capacidadeKg, double alcanceKm) {
        Drone drone = store.save(new Drone(store.nextDroneId(), capacidadeKg, alcanceKm));
        simulationService.registrarDrone(drone.id());
        return drone;
    }

    public List<Drone> listarDrones() {
        return store.drones();
    }

    public List<Long> viagensDoDrone(long droneId) {
        return store.viagemIdsDoDrone(droneId);
    }

    public Pedido criarPedido(double x, double y, double pesoKg, Prioridade prioridade) {
        Pedido pedido = new Pedido(store.nextPedidoId(), new Point(x, y), pesoKg, prioridade, StatusPedido.PENDENTE);
        double idaERetorno = PlanningAlgorithm.totalDistance(List.of(pedido));
        boolean viavel = store.drones().stream().anyMatch(drone ->
                pedido.pesoKg() <= drone.capacidadeKg() + PlanningAlgorithm.EPSILON
                        && idaERetorno <= drone.alcanceKm() + PlanningAlgorithm.EPSILON);
        if (!viavel) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "PEDIDO_INVIAVEL",
                    "Nenhum drone cadastrado suporta o peso e o percurso completo.");
        }
        return store.save(pedido);
    }

    public List<Pedido> listarPedidos() {
        return store.pedidos();
    }

    public Planejamento criarPlanejamento() {
        Lock lock = store.planningLock();
        if (!lock.tryLock()) {
            throw new ApiException(HttpStatus.CONFLICT, "PLANEJAMENTO_EM_ANDAMENTO", "Já existe um planejamento em andamento.");
        }
        try {
            List<Pedido> lote = List.copyOf(store.pendingSnapshot());
            if (lote.isEmpty()) {
                throw new ApiException(HttpStatus.CONFLICT, "SEM_PEDIDOS_PENDENTES", "Não existem pedidos pendentes para planejar.");
            }
            Planejamento calculado = algorithm.plan(store.nextPlanejamentoId(), lote, store.drones(), store::nextViagemId)
                    .comPedidosPlanejados();
            Planejamento publicado = store.publish(calculado);
            simulationService.registrarPlanejamento(publicado);
            return publicado;
        } finally {
            lock.unlock();
        }
    }

    public Planejamento buscarPlanejamento(long id) {
        return store.findPlanejamento(id).orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND, "PLANEJAMENTO_NAO_ENCONTRADO", "Planejamento não encontrado."));
    }
}
