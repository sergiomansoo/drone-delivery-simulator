package br.com.dti.drones.simulation;

import br.com.dti.drones.algorithm.PlanningAlgorithm;
import br.com.dti.drones.domain.Drone;
import br.com.dti.drones.domain.EstadoDrone;
import br.com.dti.drones.domain.Pedido;
import br.com.dti.drones.domain.Planejamento;
import br.com.dti.drones.domain.Point;
import br.com.dti.drones.domain.StatusViagem;
import br.com.dti.drones.domain.Viagem;
import br.com.dti.drones.exception.ApiException;
import br.com.dti.drones.repository.InMemoryStore;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;

@Service
public class SimulationService {
    private static final Point BASE = new Point(0.0, 0.0);

    private final InMemoryStore store;
    private final SimulationScheduler scheduler;
    private final SimulationProperties properties;
    private final Clock clock;
    private final ReentrantLock lock = new ReentrantLock();
    private final Map<Long, DroneRuntime> runtimes = new HashMap<>();
    private final Map<Long, StatusViagem> statusPorViagem = new HashMap<>();

    public SimulationService(InMemoryStore store, SimulationScheduler scheduler,
                             SimulationProperties properties, Clock clock) {
        this.store = store;
        this.scheduler = scheduler;
        this.properties = properties;
        this.clock = clock;
    }

    public void registrarDrone(long droneId) {
        lock.lock();
        try {
            runtimes.putIfAbsent(droneId, DroneRuntime.idle(droneId));
        } finally {
            lock.unlock();
        }
    }

    public void registrarPlanejamento(Planejamento planejamento) {
        lock.lock();
        try {
            planejamento.viagens().forEach(viagem ->
                    statusPorViagem.putIfAbsent(viagem.id(), StatusViagem.PLANEJADA));
            planejamento.filasPorDrone().forEach((droneId, viagemIds) -> {
                DroneRuntime atual = runtimes.computeIfAbsent(droneId, DroneRuntime::idle);
                runtimes.put(droneId, atual.comViagensAdicionadas(viagemIds));
            });
        } finally {
            lock.unlock();
        }
    }

    public SimulationSnapshot iniciarDrone(long droneId) {
        lock.lock();
        try {
            if (store.findDrone(droneId).isEmpty()) {
                throw new ApiException(HttpStatus.NOT_FOUND, "DRONE_NAO_ENCONTRADO", "Drone não encontrado.");
            }
            iniciarSePronto(droneId, true);
            return snapshotLocked();
        } finally {
            lock.unlock();
        }
    }

    public SimulationSnapshot iniciarTodos() {
        lock.lock();
        try {
            List<Long> prontos = runtimes.values().stream()
                    .filter(runtime -> runtime.estado() == EstadoDrone.IDLE && !runtime.viagensPendentes().isEmpty())
                    .map(DroneRuntime::droneId)
                    .sorted()
                    .toList();
            if (prontos.isEmpty()) {
                throw new ApiException(HttpStatus.CONFLICT, "NENHUM_DRONE_PRONTO",
                        "Não há drones ociosos com viagem planejada.");
            }
            prontos.forEach(droneId -> iniciarSePronto(droneId, false));
            return snapshotLocked();
        } finally {
            lock.unlock();
        }
    }

    public SimulationSnapshot status() {
        lock.lock();
        try {
            store.drones().forEach(drone -> runtimes.putIfAbsent(drone.id(), DroneRuntime.idle(drone.id())));
            return snapshotLocked();
        } finally {
            lock.unlock();
        }
    }

    public StatusViagem statusDaViagem(long viagemId) {
        lock.lock();
        try {
            return statusPorViagem.getOrDefault(viagemId, StatusViagem.PLANEJADA);
        } finally {
            lock.unlock();
        }
    }

    private void iniciarSePronto(long droneId, boolean erroQuandoNaoPronto) {
        DroneRuntime runtime = runtimes.computeIfAbsent(droneId, DroneRuntime::idle);
        if (runtime.estado() != EstadoDrone.IDLE) {
            if (runtime.estado() == EstadoDrone.RECARREGANDO && !runtime.viagensPendentes().isEmpty()) {
                validarBateriaSuficiente(runtime, viagemDaFila(runtime));
            }
            if (erroQuandoNaoPronto) {
                throw new ApiException(HttpStatus.CONFLICT, "DRONE_OCUPADO",
                        "Drone já possui uma viagem em execução.");
            }
            return;
        }
        if (runtime.viagensPendentes().isEmpty()) {
            if (erroQuandoNaoPronto) {
                throw new ApiException(HttpStatus.CONFLICT, "DRONE_SEM_VIAGEM",
                        "Drone não possui viagem planejada.");
            }
            return;
        }

        Viagem viagem = viagemDaFila(runtime);
        validarBateriaSuficiente(runtime, viagem);
        long viagemId = viagem.id();
        List<Long> restantes = List.copyOf(runtime.viagensPendentes().subList(1, runtime.viagensPendentes().size()));
        Duration atraso = properties.carregamento();
        Instant proxima = proximaTransicao(atraso);
        statusPorViagem.put(viagemId, StatusViagem.EM_EXECUCAO);
        runtimes.put(droneId, new DroneRuntime(droneId, EstadoDrone.CARREGANDO, runtime.bateriaPercentual(), viagemId,
                0, null, proxima, runtime.viagensConcluidas(), restantes));
        agendar(atraso, new EventoSimulacao(droneId, viagemId, 0, TipoEventoSimulacao.FIM_CARREGAMENTO));
    }

    private void agendar(Duration atraso, EventoSimulacao evento) {
        scheduler.schedule(atraso, () -> executar(evento));
    }

    private void executar(EventoSimulacao evento) {
        lock.lock();
        try {
            DroneRuntime runtime = runtimes.get(evento.droneId());
            if (evento.tipo() == TipoEventoSimulacao.FIM_RECARGA) {
                finalizarRecarga(runtime);
                return;
            }
            if (!eventoEsperado(runtime, evento)) {
                return;
            }
            Viagem viagem = store.findViagem(evento.viagemId()).orElse(null);
            if (viagem == null) {
                return;
            }
            switch (evento.tipo()) {
                case FIM_CARREGAMENTO -> finalizarCarregamento(runtime, viagem);
                case CHEGADA_PEDIDO -> chegarAoPedido(runtime, viagem, evento.indicePedido());
                case FIM_ENTREGA -> finalizarEntrega(runtime, viagem, evento.indicePedido());
                case CHEGADA_BASE -> chegarBase(runtime, viagem);
                case FIM_RECARGA -> throw new IllegalStateException("evento de recarga já deveria ter sido tratado");
            }
        } finally {
            lock.unlock();
        }
    }

    private boolean eventoEsperado(DroneRuntime runtime, EventoSimulacao evento) {
        if (runtime == null || runtime.viagemAtualId() == null || runtime.viagemAtualId() != evento.viagemId()) {
            return false;
        }
        return switch (evento.tipo()) {
            case FIM_CARREGAMENTO -> runtime.estado() == EstadoDrone.CARREGANDO;
            case CHEGADA_PEDIDO -> runtime.estado() == EstadoDrone.EM_VOO
                    && runtime.indicePedidoAtual() == evento.indicePedido();
            case FIM_ENTREGA -> runtime.estado() == EstadoDrone.ENTREGANDO
                    && runtime.indicePedidoAtual() == evento.indicePedido();
            case CHEGADA_BASE -> runtime.estado() == EstadoDrone.RETORNANDO;
            case FIM_RECARGA -> false;
        };
    }

    private void finalizarCarregamento(DroneRuntime runtime, Viagem viagem) {
        viagem.pedidos().forEach(pedido -> store.marcarEmEntrega(pedido.id()));
        Pedido primeiro = viagem.pedidos().get(0);
        Duration atraso = duracaoVoo(viagem, 0);
        Instant proxima = proximaTransicao(atraso);
        runtimes.put(runtime.droneId(), new DroneRuntime(runtime.droneId(), EstadoDrone.EM_VOO,
                runtime.bateriaPercentual(),
                viagem.id(), 0, primeiro.id(), proxima, runtime.viagensConcluidas(), runtime.viagensPendentes()));
        agendar(atraso, new EventoSimulacao(runtime.droneId(), viagem.id(), 0, TipoEventoSimulacao.CHEGADA_PEDIDO));
    }

    private void chegarAoPedido(DroneRuntime runtime, Viagem viagem, int indicePedido) {
        Pedido pedido = pedidoDaViagem(viagem, indicePedido);
        double bateriaRestante = bateriaAposTrecho(runtime, viagem, indicePedido);
        Duration atraso = properties.entrega();
        Instant proxima = proximaTransicao(atraso);
        runtimes.put(runtime.droneId(), new DroneRuntime(runtime.droneId(), EstadoDrone.ENTREGANDO,
                bateriaRestante,
                viagem.id(), indicePedido, pedido.id(), proxima, runtime.viagensConcluidas(), runtime.viagensPendentes()));
        agendar(atraso, new EventoSimulacao(runtime.droneId(), viagem.id(), indicePedido, TipoEventoSimulacao.FIM_ENTREGA));
    }

    private void finalizarEntrega(DroneRuntime runtime, Viagem viagem, int indicePedido) {
        Pedido pedidoAtual = pedidoDaViagem(viagem, indicePedido);
        store.marcarEntregue(pedidoAtual.id());

        int proximoIndice = indicePedido + 1;
        if (proximoIndice < viagem.pedidos().size()) {
            Pedido proximoPedido = pedidoDaViagem(viagem, proximoIndice);
            Duration atraso = duracaoVoo(viagem, proximoIndice);
            Instant proxima = proximaTransicao(atraso);
            runtimes.put(runtime.droneId(), new DroneRuntime(runtime.droneId(), EstadoDrone.EM_VOO,
                    runtime.bateriaPercentual(),
                    viagem.id(), proximoIndice, proximoPedido.id(), proxima,
                    runtime.viagensConcluidas(), runtime.viagensPendentes()));
            agendar(atraso, new EventoSimulacao(runtime.droneId(), viagem.id(), proximoIndice,
                    TipoEventoSimulacao.CHEGADA_PEDIDO));
            return;
        }

        Duration atraso = duracaoVoo(viagem, viagem.pedidos().size());
        Instant proxima = proximaTransicao(atraso);
        runtimes.put(runtime.droneId(), new DroneRuntime(runtime.droneId(), EstadoDrone.RETORNANDO,
                runtime.bateriaPercentual(),
                viagem.id(), indicePedido, null, proxima, runtime.viagensConcluidas(), runtime.viagensPendentes()));
        agendar(atraso, new EventoSimulacao(runtime.droneId(), viagem.id(), indicePedido,
                TipoEventoSimulacao.CHEGADA_BASE));
    }

    private void chegarBase(DroneRuntime runtime, Viagem viagem) {
        statusPorViagem.put(viagem.id(), StatusViagem.CONCLUIDA);
        double bateriaRestante = bateriaAposTrecho(runtime, viagem, viagem.pedidos().size());
        long viagensConcluidas = runtime.viagensConcluidas() + 1;
        if (bateriaRestante >= 100.0 - PlanningAlgorithm.EPSILON) {
            runtimes.put(runtime.droneId(), new DroneRuntime(runtime.droneId(), EstadoDrone.IDLE,
                    100.0, null, 0, null, null, viagensConcluidas, runtime.viagensPendentes()));
            return;
        }

        double bateriaFaltante = 100.0 - bateriaRestante;
        Duration atraso = properties.recarga(bateriaFaltante);
        Instant proxima = proximaTransicao(atraso);
        runtimes.put(runtime.droneId(), new DroneRuntime(runtime.droneId(), EstadoDrone.RECARREGANDO,
                bateriaRestante, null, 0, null, proxima, viagensConcluidas, runtime.viagensPendentes()));
        agendar(atraso, new EventoSimulacao(runtime.droneId(), 0L, 0, TipoEventoSimulacao.FIM_RECARGA));
    }

    private void finalizarRecarga(DroneRuntime runtime) {
        if (runtime == null || runtime.estado() != EstadoDrone.RECARREGANDO) {
            return;
        }
        runtimes.put(runtime.droneId(), new DroneRuntime(runtime.droneId(), EstadoDrone.IDLE,
                100.0, null, 0, null, null, runtime.viagensConcluidas(), runtime.viagensPendentes()));
    }

    private Pedido pedidoDaViagem(Viagem viagem, int indicePedido) {
        if (indicePedido < 0 || indicePedido >= viagem.pedidos().size()) {
            throw new IllegalStateException("índice de pedido inválido para a viagem");
        }
        return viagem.pedidos().get(indicePedido);
    }

    private Duration duracaoVoo(Viagem viagem, int indiceTrecho) {
        return properties.voo(viagem.rota().trechos().get(indiceTrecho).distanciaKm());
    }

    private double bateriaNecessariaPercentual(Viagem viagem) {
        Drone drone = store.findDrone(viagem.droneId()).orElseThrow(() -> new IllegalStateException(
                "Drone da viagem não encontrado no repositório."));
        return viagem.distanciaTotalKm() / drone.alcanceKm() * 100.0;
    }

    private Viagem viagemDaFila(DroneRuntime runtime) {
        long viagemId = runtime.viagensPendentes().get(0);
        return store.findViagem(viagemId).orElseThrow(() -> new IllegalStateException(
                "Viagem planejada não encontrada no repositório."));
    }

    private void validarBateriaSuficiente(DroneRuntime runtime, Viagem viagem) {
        if (runtime.bateriaPercentual() + PlanningAlgorithm.EPSILON < bateriaNecessariaPercentual(viagem)) {
            throw new ApiException(HttpStatus.CONFLICT, "BATERIA_INSUFICIENTE",
                    "A bateria atual não é suficiente para realizar a viagem completa.");
        }
    }

    private double bateriaAposTrecho(DroneRuntime runtime, Viagem viagem, int indiceTrecho) {
        Drone drone = store.findDrone(runtime.droneId()).orElseThrow(() -> new IllegalStateException(
                "Drone em execução não encontrado no repositório."));
        double consumo = viagem.rota().trechos().get(indiceTrecho).distanciaKm() / drone.alcanceKm() * 100.0;
        if (runtime.bateriaPercentual() + PlanningAlgorithm.EPSILON < consumo) {
            throw new IllegalStateException("bateria insuficiente para concluir um trecho da viagem");
        }
        return Math.max(0.0, runtime.bateriaPercentual() - consumo);
    }

    private Instant proximaTransicao(Duration atraso) {
        return Instant.now(clock).plus(atraso);
    }

    private SimulationSnapshot snapshotLocked() {
        return new SimulationSnapshot(Instant.now(clock), runtimes.values().stream()
                .sorted(java.util.Comparator.comparingLong(DroneRuntime::droneId))
                .toList());
    }
}
