package br.com.dti.drones.service;

import br.com.dti.drones.algorithm.PlanningAlgorithm;
import br.com.dti.drones.domain.Drone;
import br.com.dti.drones.domain.Pedido;
import br.com.dti.drones.domain.Planejamento;
import br.com.dti.drones.domain.Point;
import br.com.dti.drones.domain.Prioridade;
import br.com.dti.drones.domain.StatusPedido;
import br.com.dti.drones.domain.Viagem;
import br.com.dti.drones.domain.ViagemConsulta;
import br.com.dti.drones.exception.ApiException;
import br.com.dti.drones.repository.InMemoryStore;
import br.com.dti.drones.simulation.SimulationProperties;
import br.com.dti.drones.simulation.SimulationService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.locks.Lock;

@Service
public class DeliveryService {
    private final InMemoryStore store;
    private final SimulationService simulationService;
    private final SimulationProperties simulationProperties;
    private final PlanningAlgorithm algorithm = new PlanningAlgorithm();

    public DeliveryService(InMemoryStore store, SimulationService simulationService,
                           SimulationProperties simulationProperties) {
        this.store = store;
        this.simulationService = simulationService;
        this.simulationProperties = simulationProperties;
    }

    public Drone criarDrone(double capacidadeKg, double alcanceKm) {
        Drone drone = store.save(new Drone(store.nextDroneId(), capacidadeKg, alcanceKm));
        simulationService.registrarDrone(drone.id());
        return drone;
    }

    public List<Drone> listarDrones() {
        return store.drones();
    }

    public List<Pedido> listarFilaDeEntrega() {
        return store.filaDeEntrega();
    }

    public List<Long> viagensDoDrone(long droneId) {
        return store.viagemIdsDoDrone(droneId);
    }

    public List<ViagemConsulta> listarViagens() {
        return store.viagens().stream().map(this::consultaDaViagem).toList();
    }

    public ViagemConsulta buscarViagem(long id) {
        Viagem viagem = store.findViagem(id).orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND, "VIAGEM_NAO_ENCONTRADA", "Viagem não encontrada."));
        return consultaDaViagem(viagem);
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

    private ViagemConsulta consultaDaViagem(Viagem viagem) {
        List<Pedido> pedidosAtuais = viagem.pedidos().stream()
                .map(Pedido::id)
                .map(store::findPedido)
                .map(pedido -> pedido.orElseThrow(() -> new IllegalStateException(
                        "Pedido da viagem não encontrado no repositório.")))
                .toList();
        Drone drone = store.findDrone(viagem.droneId()).orElseThrow(() -> new IllegalStateException(
                "Drone da viagem não encontrado no repositório."));
        double bateriaNecessaria = viagem.distanciaTotalKm() / drone.alcanceKm() * 100.0;
        Duration tempoEntrega = duracaoDaViagem(viagem);
        Duration recarga = bateriaNecessaria <= PlanningAlgorithm.EPSILON
                ? Duration.ZERO
                : simulationProperties.recarga(bateriaNecessaria);
        return new ViagemConsulta(viagem, pedidosAtuais, simulationService.statusDaViagem(viagem.id()),
                bateriaNecessaria, emSegundos(tempoEntrega), emSegundos(tempoEntrega.plus(recarga)));
    }

    private Duration duracaoDaViagem(Viagem viagem) {
        Duration total = simulationProperties.carregamento();
        for (int indicePedido = 0; indicePedido < viagem.pedidos().size(); indicePedido++) {
            total = total.plus(simulationProperties.voo(viagem.rota().trechos().get(indicePedido).distanciaKm()));
            total = total.plus(simulationProperties.entrega());
        }
        return total.plus(simulationProperties.voo(viagem.rota().trechos().get(viagem.pedidos().size()).distanciaKm()));
    }

    private double emSegundos(Duration duracao) {
        return duracao.toMillis() / 1_000.0;
    }
}
