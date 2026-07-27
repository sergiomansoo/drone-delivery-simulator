package br.com.dti.drones.simulation;

import br.com.dti.drones.algorithm.PlanningAlgorithm;
import br.com.dti.drones.domain.Drone;
import br.com.dti.drones.domain.EstadoDrone;
import br.com.dti.drones.domain.Pedido;
import br.com.dti.drones.domain.Planejamento;
import br.com.dti.drones.domain.Point;
import br.com.dti.drones.domain.Prioridade;
import br.com.dti.drones.domain.RelatorioOperacional;
import br.com.dti.drones.domain.RotaViagem;
import br.com.dti.drones.domain.StatusPedido;
import br.com.dti.drones.domain.StatusViagem;
import br.com.dti.drones.domain.TrechoRota;
import br.com.dti.drones.domain.Viagem;
import br.com.dti.drones.exception.ApiException;
import br.com.dti.drones.repository.InMemoryStore;
import br.com.dti.drones.service.DeliveryService;
import org.springframework.http.HttpStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SimulationServiceTest {
    private final InMemoryStore store = new InMemoryStore();
    private final ManualSimulationScheduler scheduler = new ManualSimulationScheduler();
    private SimulationService simulation;
    private SimulationProperties properties;
    private DeliveryService deliveryService;

    @BeforeEach
    void setUp() {
        properties = new SimulationProperties(5, 3, 1.0, 10.0);
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        simulation = new SimulationService(store, scheduler, properties, clock);
        deliveryService = new DeliveryService(store, simulation, properties, clock);
    }

    @Test
    void keepsPlanningPassiveAndExecutesTheCompleteStateCycleAfterManualStart() {
        registrarDrone(1, 10, 50);
        Pedido primeiro = salvarPedido(1, 2, 0, 1);
        Pedido segundo = salvarPedido(2, 5, 0, 1);
        publicarPlano(1, List.of(criarViagem(1, 1, List.of(primeiro, segundo))), Map.of(1L, List.of(1L)));

        assertThat(statusDo(1).estado()).isEqualTo(EstadoDrone.IDLE);
        assertThat(simulation.statusDaViagem(1)).isEqualTo(StatusViagem.PLANEJADA);
        assertThat(store.pedidos()).extracting(Pedido::status).containsOnly(StatusPedido.PLANEJADO);

        simulation.iniciarDrone(1);
        assertThat(statusDo(1).estado()).isEqualTo(EstadoDrone.CARREGANDO);
        assertThat(statusDo(1).bateriaPercentual()).isEqualTo(100.0);
        assertThat(simulation.statusDaViagem(1)).isEqualTo(StatusViagem.EM_EXECUCAO);

        scheduler.runNext();
        assertThat(statusDo(1).estado()).isEqualTo(EstadoDrone.EM_VOO);
        assertThat(statusDo(1).bateriaPercentual()).isEqualTo(100.0);
        assertThat(store.pedidos()).extracting(Pedido::status).containsOnly(StatusPedido.EM_ENTREGA);

        scheduler.runNext();
        assertThat(statusDo(1).estado()).isEqualTo(EstadoDrone.ENTREGANDO);
        assertThat(statusDo(1).bateriaPercentual()).isEqualTo(96.0);

        scheduler.runNext();
        assertThat(statusDo(1).estado()).isEqualTo(EstadoDrone.EM_VOO);
        assertThat(statusDo(1).bateriaPercentual()).isEqualTo(96.0);
        assertThat(store.pedidos()).extracting(Pedido::status)
                .containsExactly(StatusPedido.ENTREGUE, StatusPedido.EM_ENTREGA);

        scheduler.runNext();
        assertThat(statusDo(1).estado()).isEqualTo(EstadoDrone.ENTREGANDO);
        assertThat(statusDo(1).bateriaPercentual()).isEqualTo(90.0);

        scheduler.runNext();
        assertThat(statusDo(1).estado()).isEqualTo(EstadoDrone.RETORNANDO);
        assertThat(statusDo(1).bateriaPercentual()).isEqualTo(90.0);

        scheduler.runNext();
        assertThat(statusDo(1).estado()).isEqualTo(EstadoDrone.RECARREGANDO);
        assertThat(statusDo(1).bateriaPercentual()).isEqualTo(80.0);
        assertThat(statusDo(1).viagemAtualId()).isNull();
        assertThat(simulation.statusDaViagem(1)).isEqualTo(StatusViagem.CONCLUIDA);
        assertThat(store.pedidos()).extracting(Pedido::status).containsOnly(StatusPedido.ENTREGUE);

        scheduler.runNext();
        assertThat(statusDo(1).estado()).isEqualTo(EstadoDrone.IDLE);
        assertThat(statusDo(1).bateriaPercentual()).isEqualTo(100.0);
        assertThat(statusDo(1).viagensConcluidas()).isEqualTo(1);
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

    @Test
    void keepsTheNextTripQueuedUntilItIsManuallyLaunchedAfterRecharge() {
        registrarDrone(1, 10, 50);
        Pedido primeiro = salvarPedido(1, 2, 0, 1);
        Pedido segundo = salvarPedido(2, 25, 0, 1);
        publicarPlano(1, List.of(criarViagem(1, 1, List.of(primeiro)), criarViagem(2, 1, List.of(segundo))),
                Map.of(1L, List.of(1L, 2L)));

        simulation.iniciarDrone(1);
        for (int indice = 0; indice < 4; indice++) {
            scheduler.runNext();
        }
        assertThat(statusDo(1).estado()).isEqualTo(EstadoDrone.RECARREGANDO);
        assertThatThrownBy(() -> simulation.iniciarDrone(1))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.status()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(exception.codigo()).isEqualTo("BATERIA_INSUFICIENTE");
                });

        scheduler.runNext();

        DroneRuntime recarregado = statusDo(1);
        assertThat(recarregado.estado()).isEqualTo(EstadoDrone.IDLE);
        assertThat(recarregado.bateriaPercentual()).isEqualTo(100.0);
        assertThat(recarregado.viagemAtualId()).isNull();
        assertThat(recarregado.viagensPendentes()).containsExactly(2L);
        assertThat(simulation.statusDaViagem(1)).isEqualTo(StatusViagem.CONCLUIDA);
        assertThat(simulation.statusDaViagem(2)).isEqualTo(StatusViagem.PLANEJADA);
        assertThat(scheduler.size()).isZero();

        simulation.iniciarDrone(1);
        assertThat(statusDo(1).estado()).isEqualTo(EstadoDrone.CARREGANDO);
        assertThat(statusDo(1).viagemAtualId()).isEqualTo(2L);
    }

    @Test
    void returnsDirectlyToIdleForAZeroDistanceTrip() {
        registrarDrone(1, 10, 50);
        Pedido pedidoNaBase = salvarPedido(1, 0, 0, 1);
        publicarPlano(1, List.of(criarViagem(1, 1, List.of(pedidoNaBase))), Map.of(1L, List.of(1L)));

        simulation.iniciarDrone(1);
        for (int indice = 0; indice < 4; indice++) {
            scheduler.runNext();
        }

        assertThat(statusDo(1).estado()).isEqualTo(EstadoDrone.IDLE);
        assertThat(statusDo(1).bateriaPercentual()).isEqualTo(100.0);
        assertThat(simulation.statusDaViagem(1)).isEqualTo(StatusViagem.CONCLUIDA);
        assertThat(scheduler.size()).isZero();
    }

    @Test
    void calculatesRechargeDurationFromConfiguredPercentagePerSecond() {
        assertThat(new SimulationProperties(5, 3, 1.0, 10.0).recarga(20.0))
                .isEqualTo(Duration.ofSeconds(2));
    }

    @Test
    void returnsEmptyOperationalIndicatorsBeforeAnyTripIsConcluded() {
        RelatorioOperacional relatorio = deliveryService.gerarRelatorioOperacional();

        assertThat(relatorio.tempoMedioPorEntrega()).isNull();
        assertThat(relatorio.droneMaisEficiente()).isNull();
    }

    @Test
    void calculatesWeightedAverageAndChoosesDroneWithLowestAverageDeliveryTime() {
        registrarDrone(1, 10, 50);
        registrarDrone(2, 10, 50);
        Pedido pedidoDroneUm = salvarPedido(1, 1, 0, 1);
        Pedido primeiroPedidoDroneDois = salvarPedido(2, 1, 0, 1);
        Pedido segundoPedidoDroneDois = salvarPedido(3, 2, 0, 1);
        publicarPlano(1,
                List.of(
                        criarViagem(1, 1, List.of(pedidoDroneUm)),
                        criarViagem(2, 2, List.of(primeiroPedidoDroneDois, segundoPedidoDroneDois))),
                Map.of(1L, List.of(1L), 2L, List.of(2L)));

        simulation.iniciarTodos();
        executarTodosEventosAgendados();

        RelatorioOperacional relatorio = deliveryService.gerarRelatorioOperacional();

        assertThat(relatorio.tempoMedioPorEntrega()).isEqualTo(25.0 / 3.0);
        assertThat(relatorio.droneMaisEficiente())
                .extracting(RelatorioOperacional.DroneMaisEficiente::droneId,
                        RelatorioOperacional.DroneMaisEficiente::entregasConcluidas,
                        RelatorioOperacional.DroneMaisEficiente::tempoMedioPorEntrega)
                .containsExactly(2L, 2L, 7.5);
    }

    @Test
    void breaksOperationalEfficiencyTiesByDeliveriesThenDroneId() {
        registrarDrone(1, 10, 50);
        registrarDrone(2, 10, 50);
        Pedido pedidoDroneUm = salvarPedido(1, 1, 0, 1);
        Pedido primeiroPedidoDroneDois = salvarPedido(2, 3, 0, 1);
        Pedido segundoPedidoDroneDois = salvarPedido(3, -1.5, 0, 1);
        publicarPlano(1,
                List.of(
                        criarViagem(1, 1, List.of(pedidoDroneUm)),
                        criarViagem(2, 2, List.of(primeiroPedidoDroneDois, segundoPedidoDroneDois))),
                Map.of(1L, List.of(1L), 2L, List.of(2L)));

        simulation.iniciarTodos();
        executarTodosEventosAgendados();

        RelatorioOperacional relatorio = deliveryService.gerarRelatorioOperacional();

        assertThat(relatorio.droneMaisEficiente())
                .extracting(RelatorioOperacional.DroneMaisEficiente::droneId,
                        RelatorioOperacional.DroneMaisEficiente::entregasConcluidas,
                        RelatorioOperacional.DroneMaisEficiente::tempoMedioPorEntrega)
                .containsExactly(2L, 2L, 10.0);

    }

    @Test
    void breaksRemainingOperationalEfficiencyTiesByLowestDroneId() {
        registrarDrone(1, 10, 50);
        registrarDrone(2, 10, 50);
        Pedido pedidoDroneUm = salvarPedido(1, 1, 0, 1);
        Pedido pedidoDroneDois = salvarPedido(2, 1, 0, 1);
        publicarPlano(1,
                List.of(
                        criarViagem(1, 1, List.of(pedidoDroneUm)),
                        criarViagem(2, 2, List.of(pedidoDroneDois))),
                Map.of(1L, List.of(1L), 2L, List.of(2L)));

        simulation.iniciarTodos();
        executarTodosEventosAgendados();

        RelatorioOperacional relatorio = deliveryService.gerarRelatorioOperacional();

        assertThat(relatorio.droneMaisEficiente())
                .extracting(RelatorioOperacional.DroneMaisEficiente::droneId)
                .isEqualTo(1L);
    }

    @Test
    void usesThePersistedDetourForFlightDurationAndBatteryConsumption() {
        registrarDrone(1, 10, 50);
        Pedido pedido = salvarPedido(1, 5, 0, 1);
        TrechoRota ida = trecho(new Point(0, 0), new Point(5, 0),
                List.of(new Point(0, 0), new Point(0, 5), new Point(5, 0)));
        TrechoRota volta = trecho(new Point(5, 0), new Point(0, 0),
                List.of(new Point(5, 0), new Point(5, 5), new Point(0, 0)));
        RotaViagem rota = new RotaViagem(List.of(ida, volta), ida.distanciaKm() + volta.distanciaKm());
        Viagem viagem = new Viagem(1, 1, List.of(pedido), 1, rota.distanciaTotalKm(), rota);
        publicarPlano(1, List.of(viagem), Map.of(1L, List.of(1L)));

        simulation.iniciarDrone(1);
        scheduler.runNext();

        assertThat(scheduler.ultimoAtraso()).isEqualTo(Duration.ofMillis(Math.round(ida.distanciaKm() * 1_000)));

        scheduler.runNext();

        assertThat(statusDo(1).bateriaPercentual()).isLessThan(90.0);
        assertThat(statusDo(1).bateriaPercentual()).isEqualTo(100.0 - ida.distanciaKm() / 50.0 * 100.0);
    }

    @Test
    void carriesTheRouteCalculatedFromAnExclusionZoneThroughPlanningAndSimulation() {
        deliveryService.criarDrone(10, 50);
        deliveryService.criarZona(5, 0, 1);
        deliveryService.criarPedido(10, 0, 1, Prioridade.ALTA);
        Planejamento planejamento = deliveryService.criarPlanejamento();
        Viagem viagem = planejamento.viagens().getFirst();
        double distanciaDeIda = viagem.rota().trechos().getFirst().distanciaKm();

        assertThat(viagem.rota().trechos().getFirst().pontos()).hasSizeGreaterThan(2);
        assertThat(viagem.distanciaTotalKm()).isGreaterThan(20.0);

        simulation.iniciarDrone(1);
        scheduler.runNext();
        assertThat(scheduler.ultimoAtraso()).isEqualTo(properties.voo(distanciaDeIda));

        scheduler.runNext();
        assertThat(statusDo(1).bateriaPercentual()).isEqualTo(100.0 - distanciaDeIda / 50.0 * 100.0);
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

    private TrechoRota trecho(Point origem, Point destino, List<Point> pontos) {
        return new TrechoRota(origem, destino, pontos, TrechoRota.distanciaDosPontos(pontos));
    }

    private void executarTodosEventosAgendados() {
        while (scheduler.size() > 0) {
            scheduler.runNext();
        }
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
