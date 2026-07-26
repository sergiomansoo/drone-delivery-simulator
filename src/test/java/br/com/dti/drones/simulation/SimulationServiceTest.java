package br.com.dti.drones.simulation;

import br.com.dti.drones.algorithm.PlanningAlgorithm;
import br.com.dti.drones.domain.Drone;
import br.com.dti.drones.domain.EstadoDrone;
import br.com.dti.drones.domain.Pedido;
import br.com.dti.drones.domain.Planejamento;
import br.com.dti.drones.domain.Point;
import br.com.dti.drones.domain.Prioridade;
import br.com.dti.drones.domain.StatusPedido;
import br.com.dti.drones.domain.Viagem;
import br.com.dti.drones.repository.InMemoryStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SimulationServiceTest {
    private final InMemoryStore store = new InMemoryStore();
    private final ManualSimulationScheduler scheduler = new ManualSimulationScheduler();
    private SimulationService simulation;

    @BeforeEach
    void setUp() {
        simulation = new SimulationService(store, scheduler, new SimulationProperties(5, 3, 1.0),
                Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void keepsPlanningPassiveAndExecutesTheCompleteStateCycleAfterManualStart() {
        registrarDrone(1, 10, 50);
        Pedido primeiro = salvarPedido(1, 2, 0, 1);
        Pedido segundo = salvarPedido(2, 5, 0, 1);
        publicarPlano(1, List.of(criarViagem(1, 1, List.of(primeiro, segundo))), Map.of(1L, List.of(1L)));

        assertThat(statusDo(1).estado()).isEqualTo(EstadoDrone.IDLE);
        assertThat(store.pedidos()).extracting(Pedido::status).containsOnly(StatusPedido.PLANEJADO);

        simulation.iniciarDrone(1);
        assertThat(statusDo(1).estado()).isEqualTo(EstadoDrone.CARREGANDO);

        scheduler.runNext();
        assertThat(statusDo(1).estado()).isEqualTo(EstadoDrone.EM_VOO);
        assertThat(store.pedidos()).extracting(Pedido::status).containsOnly(StatusPedido.EM_ENTREGA);

        scheduler.runNext();
        assertThat(statusDo(1).estado()).isEqualTo(EstadoDrone.ENTREGANDO);

        scheduler.runNext();
        assertThat(statusDo(1).estado()).isEqualTo(EstadoDrone.EM_VOO);
        assertThat(store.pedidos()).extracting(Pedido::status)
                .containsExactly(StatusPedido.ENTREGUE, StatusPedido.EM_ENTREGA);

        while (scheduler.size() > 0) {
            scheduler.runNext();
        }
        assertThat(statusDo(1).estado()).isEqualTo(EstadoDrone.IDLE);
        assertThat(statusDo(1).viagensConcluidas()).isEqualTo(1);
        assertThat(store.pedidos()).extracting(Pedido::status).containsOnly(StatusPedido.ENTREGUE);
    }

    @Test
    void letsDronesNaturallyRemainInDifferentStatesWhenTheirEventsOccurAtDifferentTimes() {
        registrarDrone(1, 3, 20);
        registrarDrone(2, 10, 50);
        Pedido pedidoCurto = salvarPedido(1, 2, 0, 2);
        Pedido pedidoLongo = salvarPedido(2, 15, 0, 8);
        publicarPlano(1,
                List.of(criarViagem(1, 1, List.of(pedidoCurto)), criarViagem(2, 2, List.of(pedidoLongo))),
                Map.of(1L, List.of(1L), 2L, List.of(2L)));

        simulation.iniciarTodos();
        scheduler.runNext();

        assertThat(statusDo(1).estado()).isEqualTo(EstadoDrone.EM_VOO);
        assertThat(statusDo(2).estado()).isEqualTo(EstadoDrone.CARREGANDO);
    }

    private void registrarDrone(long id, double capacidade, double alcance) {
        store.save(new Drone(id, capacidade, alcance));
        simulation.registrarDrone(id);
    }

    private Pedido salvarPedido(long id, double x, double y, double peso) {
        Pedido pedido = new Pedido(id, new Point(x, y), peso, Prioridade.ALTA, StatusPedido.PENDENTE);
        return store.save(pedido);
    }

    private Viagem criarViagem(long id, long droneId, List<Pedido> pedidos) {
        return new Viagem(id, droneId, pedidos, pedidos.stream().mapToDouble(Pedido::pesoKg).sum(),
                PlanningAlgorithm.totalDistance(pedidos));
    }

    private void publicarPlano(long id, List<Viagem> viagens, Map<Long, List<Long>> filas) {
        Planejamento plano = new Planejamento(id, viagens.stream().flatMap(viagem -> viagem.pedidos().stream())
                .map(Pedido::id).toList(), viagens, filas).comPedidosPlanejados();
        simulation.registrarPlanejamento(store.publish(plano));
    }

    private DroneRuntime statusDo(long droneId) {
        return simulation.status().drones().stream()
                .filter(runtime -> runtime.droneId() == droneId)
                .findFirst()
                .orElseThrow();
    }
}
