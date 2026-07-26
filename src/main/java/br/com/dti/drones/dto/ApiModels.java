package br.com.dti.drones.dto;

import br.com.dti.drones.domain.Drone;
import br.com.dti.drones.domain.Pedido;
import br.com.dti.drones.domain.Planejamento;
import br.com.dti.drones.domain.Prioridade;
import br.com.dti.drones.domain.Viagem;
import br.com.dti.drones.simulation.DroneRuntime;
import br.com.dti.drones.simulation.SimulationSnapshot;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class ApiModels {
    private ApiModels() {
    }

    public record DroneRequest(@NotNull Double capacidadeKg, @NotNull Double alcanceKm) {
    }

    public record PedidoRequest(@NotNull Double x, @NotNull Double y, @NotNull Double pesoKg,
                                @NotNull Prioridade prioridade) {
    }

    public record DroneResponse(long id, double capacidadeKg, double alcanceKm, List<Long> viagemIds) {
        public static DroneResponse from(Drone drone, List<Long> viagemIds) {
            return new DroneResponse(drone.id(), drone.capacidadeKg(), drone.alcanceKm(), List.copyOf(viagemIds));
        }
    }

    public record PedidoResponse(long id, double x, double y, double pesoKg, Prioridade prioridade, String status) {
        public static PedidoResponse from(Pedido pedido) {
            return new PedidoResponse(pedido.id(), pedido.destino().x(), pedido.destino().y(), pedido.pesoKg(),
                    pedido.prioridade(), pedido.status().name());
        }
    }

    public record ViagemResponse(long id, long droneId, List<PedidoResponse> pedidos, double pesoTotalKg,
                                 double distanciaTotalKm) {
        public static ViagemResponse from(Viagem viagem) {
            return new ViagemResponse(viagem.id(), viagem.droneId(), viagem.pedidos().stream()
                    .map(PedidoResponse::from).toList(), viagem.pesoTotalKg(), viagem.distanciaTotalKm());
        }
    }

    public record PlanejamentoResponse(long id, List<Long> pedidosConsiderados, List<ViagemResponse> viagens,
                                       Map<Long, List<Long>> filasPorDrone) {
        public static PlanejamentoResponse from(Planejamento planejamento) {
            return new PlanejamentoResponse(planejamento.id(), planejamento.pedidosConsiderados(), planejamento.viagens()
                    .stream().map(ViagemResponse::from).toList(), planejamento.filasPorDrone());
        }
    }

    public record DroneStatusResponse(long droneId, String estado, Long viagemAtualId,
                                      Long pedidoAtualId, List<Long> viagensPendentes,
                                      Instant proximaTransicaoEm, long viagensConcluidas) {
        public static DroneStatusResponse from(DroneRuntime runtime) {
            return new DroneStatusResponse(runtime.droneId(), runtime.estado().name(), runtime.viagemAtualId(),
                    runtime.pedidoAtualId(), runtime.viagensPendentes(), runtime.proximaTransicaoEm(),
                    runtime.viagensConcluidas());
        }
    }

    public record SimulationStatusResponse(Instant consultadoEm, List<DroneStatusResponse> drones) {
        public static SimulationStatusResponse from(SimulationSnapshot snapshot) {
            return new SimulationStatusResponse(snapshot.consultadoEm(), snapshot.drones().stream()
                    .map(DroneStatusResponse::from).toList());
        }
    }
}
