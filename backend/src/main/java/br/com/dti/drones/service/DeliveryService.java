package br.com.dti.drones.service;

import br.com.dti.drones.algorithm.PlanningAlgorithm;
import br.com.dti.drones.algorithm.PlanejadorRotaSegura;
import br.com.dti.drones.domain.Drone;
import br.com.dti.drones.domain.Pedido;
import br.com.dti.drones.domain.Planejamento;
import br.com.dti.drones.domain.Point;
import br.com.dti.drones.domain.Prioridade;
import br.com.dti.drones.domain.RelatorioOperacional;
import br.com.dti.drones.domain.StatusPedido;
import br.com.dti.drones.domain.StatusViagem;
import br.com.dti.drones.domain.Viagem;
import br.com.dti.drones.domain.ViagemConsulta;
import br.com.dti.drones.domain.ZonaExclusao;
import br.com.dti.drones.exception.ApiException;
import br.com.dti.drones.exception.RotaBloqueadaException;
import br.com.dti.drones.repository.InMemoryStore;
import br.com.dti.drones.simulation.SimulationProperties;
import br.com.dti.drones.simulation.SimulationService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.locks.Lock;

@Service
public class DeliveryService {
    private static final Point BASE = new Point(0.0, 0.0);

    private final InMemoryStore store;
    private final SimulationService simulationService;
    private final SimulationProperties simulationProperties;
    private final Clock clock;
    private final PlanningAlgorithm algorithm = new PlanningAlgorithm();

    public DeliveryService(InMemoryStore store, SimulationService simulationService,
                           SimulationProperties simulationProperties, Clock clock) {
        this.store = store;
        this.simulationService = simulationService;
        this.simulationProperties = simulationProperties;
        this.clock = clock;
    }

    public Drone criarDrone(double capacidadeKg, double alcanceKm) {
        Drone drone = store.save(new Drone(store.nextDroneId(), capacidadeKg, alcanceKm));
        simulationService.registrarDrone(drone.id());
        return drone;
    }

    public List<Drone> listarDrones() {
        return store.drones();
    }

    public ZonaExclusao criarZona(double x, double y, double raioKm) {
        ZonaExclusao zona = new ZonaExclusao(store.nextZonaId(), new Point(x, y), raioKm);
        if (zona.contem(BASE, PlanejadorRotaSegura.MARGEM_SEGURANCA_KM + PlanningAlgorithm.EPSILON)) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "BASE_EM_ZONA_EXCLUSA",
                    "A zona de exclusao nao pode conter a base.");
        }
        boolean contemDestinoAtivo = store.pedidos().stream()
                .filter(pedido -> pedido.status() != StatusPedido.ENTREGUE)
                .anyMatch(pedido -> zona.contem(pedido.destino(),
                        PlanejadorRotaSegura.MARGEM_SEGURANCA_KM + PlanningAlgorithm.EPSILON));
        if (contemDestinoAtivo) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "ZONA_CONTEM_DESTINO_ATIVO",
                    "A zona de exclusao nao pode conter o destino de um pedido ativo.");
        }
        return store.save(zona);
    }

    public List<ZonaExclusao> listarZonas() {
        return store.zonas();
    }

    public void removerZona(long id) {
        if (!store.deleteZona(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "ZONA_NAO_ENCONTRADA", "Zona de exclusao nao encontrada.");
        }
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

    public RelatorioOperacional gerarRelatorioOperacional() {
        List<ViagemConsulta> concluidas = store.viagens().stream()
                .map(this::consultaDaViagem)
                .filter(consulta -> consulta.status() == StatusViagem.CONCLUIDA)
                .toList();
        long totalEntregas = concluidas.stream().mapToLong(consulta -> consulta.pedidos().size()).sum();
        if (totalEntregas == 0) {
            return new RelatorioOperacional(null, null);
        }

        Map<Long, ResumoDrone> resumosPorDrone = new HashMap<>();
        double tempoTotal = 0.0;
        for (ViagemConsulta consulta : concluidas) {
            long droneId = consulta.viagem().droneId();
            long entregas = consulta.pedidos().size();
            tempoTotal += consulta.tempoEstimadoEntrega();
            resumosPorDrone.computeIfAbsent(droneId, ResumoDrone::new)
                    .adicionar(consulta.tempoEstimadoEntrega(), entregas);
        }

        RelatorioOperacional.DroneMaisEficiente maisEficiente = resumosPorDrone.values().stream()
                .map(ResumoDrone::comoIndicador)
                .min(this::compararEficiencia)
                .orElseThrow();
        return new RelatorioOperacional(tempoTotal / totalEntregas, maisEficiente);
    }

    public ViagemConsulta buscarViagem(long id) {
        Viagem viagem = store.findViagem(id).orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND, "VIAGEM_NAO_ENCONTRADA", "Viagem não encontrada."));
        return consultaDaViagem(viagem);
    }

    public Pedido criarPedido(double x, double y, double pesoKg, Prioridade prioridade) {
        Pedido pedido = new Pedido(store.nextPedidoId(), new Point(x, y), pesoKg, prioridade, StatusPedido.PENDENTE,
                Instant.now(clock));
        PlanejadorRotaSegura roteador = new PlanejadorRotaSegura(store.zonas());
        if (!roteador.pontoSeguro(pedido.destino())) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "DESTINO_EM_ZONA_EXCLUSA",
                    "O destino do pedido esta em uma zona de exclusao aerea.");
        }
        double idaERetorno;
        try {
            idaERetorno = roteador.calcularViagem(List.of(pedido)).distanciaTotalKm();
        } catch (RotaBloqueadaException exception) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "ROTA_BLOQUEADA", exception.getMessage());
        }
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
            PlanejadorRotaSegura roteador = new PlanejadorRotaSegura(List.copyOf(store.zonas()));
            Planejamento calculado;
            try {
                calculado = algorithm.plan(store.nextPlanejamentoId(), lote, store.drones(), store::nextViagemId, roteador)
                        .comPedidosPlanejados();
            } catch (RotaBloqueadaException exception) {
                throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "ROTA_BLOQUEADA", exception.getMessage());
            }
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

    private int compararEficiencia(RelatorioOperacional.DroneMaisEficiente primeiro,
                                   RelatorioOperacional.DroneMaisEficiente segundo) {
        int comparacao = compararDouble(primeiro.tempoMedioPorEntrega(), segundo.tempoMedioPorEntrega());
        if (comparacao != 0) {
            return comparacao;
        }
        comparacao = Long.compare(segundo.entregasConcluidas(), primeiro.entregasConcluidas());
        if (comparacao != 0) {
            return comparacao;
        }
        return Long.compare(primeiro.droneId(), segundo.droneId());
    }

    private int compararDouble(double primeiro, double segundo) {
        if (Math.abs(primeiro - segundo) <= PlanningAlgorithm.EPSILON) {
            return 0;
        }
        return Double.compare(primeiro, segundo);
    }

    private static final class ResumoDrone {
        private final long droneId;
        private double tempoTotal;
        private long entregasConcluidas;

        private ResumoDrone(long droneId) {
            this.droneId = droneId;
        }

        private void adicionar(double tempoEstimadoEntrega, long entregas) {
            tempoTotal += tempoEstimadoEntrega;
            entregasConcluidas += entregas;
        }

        private RelatorioOperacional.DroneMaisEficiente comoIndicador() {
            return new RelatorioOperacional.DroneMaisEficiente(droneId, entregasConcluidas,
                    tempoTotal / entregasConcluidas);
        }
    }
}
