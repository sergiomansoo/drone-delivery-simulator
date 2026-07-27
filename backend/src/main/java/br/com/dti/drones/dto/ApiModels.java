package br.com.dti.drones.dto;

import br.com.dti.drones.domain.Drone;
import br.com.dti.drones.domain.Pedido;
import br.com.dti.drones.domain.Planejamento;
import br.com.dti.drones.domain.Prioridade;
import br.com.dti.drones.domain.RelatorioOperacional;
import br.com.dti.drones.domain.StatusViagem;
import br.com.dti.drones.domain.TrechoRota;
import br.com.dti.drones.domain.Viagem;
import br.com.dti.drones.domain.ViagemConsulta;
import br.com.dti.drones.domain.ZonaExclusao;
import br.com.dti.drones.simulation.DroneRuntime;
import br.com.dti.drones.simulation.SimulationSnapshot;
import io.swagger.v3.oas.annotations.media.Schema;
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

    public record ZonaExclusaoRequest(@NotNull Double x, @NotNull Double y, @NotNull Double raioKm) {
    }

    public record DroneResponse(long id, double capacidadeKg, double alcanceKm, List<Long> viagemIds) {
        public static DroneResponse from(Drone drone, List<Long> viagemIds) {
            return new DroneResponse(drone.id(), drone.capacidadeKg(), drone.alcanceKm(), List.copyOf(viagemIds));
        }
    }

    public record ZonaExclusaoResponse(long id, double x, double y, double raioKm) {
        public static ZonaExclusaoResponse from(ZonaExclusao zona) {
            return new ZonaExclusaoResponse(zona.id(), zona.centro().x(), zona.centro().y(), zona.raioKm());
        }
    }

    public record PontoResponse(double x, double y) {
        public static PontoResponse from(br.com.dti.drones.domain.Point ponto) {
            return new PontoResponse(ponto.x(), ponto.y());
        }
    }

    public record TrechoRotaResponse(PontoResponse origem, PontoResponse destino, List<PontoResponse> pontos,
                                     double distanciaKm) {
        public static TrechoRotaResponse from(TrechoRota trecho) {
            return new TrechoRotaResponse(PontoResponse.from(trecho.origem()), PontoResponse.from(trecho.destino()),
                    trecho.pontos().stream().map(PontoResponse::from).toList(), trecho.distanciaKm());
        }
    }

    public record PedidoResponse(long id, double x, double y, double pesoKg, Prioridade prioridade, String status) {
        public static PedidoResponse from(Pedido pedido) {
            return new PedidoResponse(pedido.id(), pedido.destino().x(), pedido.destino().y(), pedido.pesoKg(),
                    pedido.prioridade(), pedido.status().name());
        }
    }

    public record FilaEntregaResponse(int posicao, long pedidoId, Prioridade prioridade, Instant criadoEm,
                                      double x, double y, double pesoKg) {
        public static FilaEntregaResponse from(int posicao, Pedido pedido) {
            return new FilaEntregaResponse(posicao, pedido.id(), pedido.prioridade(), pedido.criadoEm(),
                    pedido.destino().x(), pedido.destino().y(), pedido.pesoKg());
        }
    }

    public record ViagemResponse(long id, long droneId, List<PedidoResponse> pedidos, double pesoTotalKg,
                                 double distanciaTotalKm, List<TrechoRotaResponse> trechos) {
        public static ViagemResponse from(Viagem viagem) {
            return new ViagemResponse(viagem.id(), viagem.droneId(), viagem.pedidos().stream()
                    .map(PedidoResponse::from).toList(), viagem.pesoTotalKg(), viagem.distanciaTotalKm(),
                    viagem.rota().trechos().stream().map(TrechoRotaResponse::from).toList());
        }
    }

    public record ViagemConsultaResponse(long id, long droneId, StatusViagem status, double bateriaNecessariaPercentual,
                                         @Schema(description = "Tempo estimado, em segundos, entre o lançamento e o retorno à base.", example = "18.0")
                                         double tempoEstimadoEntrega,
                                         @Schema(description = "Tempo estimado, em segundos, até concluir a viagem e recarregar o drone a 100%.", example = "23.0")
                                         double tempoCicloCompleto,
                                         List<PedidoResponse> pedidos, double pesoTotalKg,
                                         double distanciaTotalKm, List<TrechoRotaResponse> trechos) {
        public static ViagemConsultaResponse from(ViagemConsulta consulta) {
            Viagem viagem = consulta.viagem();
            return new ViagemConsultaResponse(viagem.id(), viagem.droneId(), consulta.status(),
                    consulta.bateriaNecessariaPercentual(),
                    consulta.tempoEstimadoEntrega(), consulta.tempoCicloCompleto(),
                    consulta.pedidos().stream().map(PedidoResponse::from).toList(),
                    viagem.pesoTotalKg(), viagem.distanciaTotalKm(),
                    viagem.rota().trechos().stream().map(TrechoRotaResponse::from).toList());
        }
    }

    public record PlanejamentoResponse(long id, List<Long> pedidosConsiderados, List<ViagemResponse> viagens,
                                       Map<Long, List<Long>> filasPorDrone) {
        public static PlanejamentoResponse from(Planejamento planejamento) {
            return new PlanejamentoResponse(planejamento.id(), planejamento.pedidosConsiderados(), planejamento.viagens()
                    .stream().map(ViagemResponse::from).toList(), planejamento.filasPorDrone());
        }
    }

    public record DroneStatusResponse(long droneId, String estado, double bateriaPercentual, Long viagemAtualId,
                                      Long pedidoAtualId, List<Long> viagensPendentes,
                                      Instant proximaTransicaoEm, long viagensConcluidas) {
        public static DroneStatusResponse from(DroneRuntime runtime) {
            return new DroneStatusResponse(runtime.droneId(), runtime.estado().name(), runtime.bateriaPercentual(),
                    runtime.viagemAtualId(),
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

    public record DroneMaisEficienteResponse(long droneId, long entregasConcluidas,
                                              @Schema(description = "Tempo médio estimado por pedido entregue, em segundos.")
                                              double tempoMedioPorEntrega) {
        public static DroneMaisEficienteResponse from(RelatorioOperacional.DroneMaisEficiente indicador) {
            return new DroneMaisEficienteResponse(indicador.droneId(), indicador.entregasConcluidas(),
                    indicador.tempoMedioPorEntrega());
        }
    }

    public record RelatorioOperacionalResponse(
            @Schema(description = "Tempo médio estimado por pedido entregue, em segundos. Nulo antes da primeira viagem concluída.")
            Double tempoMedioPorEntrega,
            @Schema(description = "Drone com menor tempo médio estimado por pedido. Nulo antes da primeira viagem concluída.")
            DroneMaisEficienteResponse droneMaisEficiente) {
        public static RelatorioOperacionalResponse from(RelatorioOperacional relatorio) {
            DroneMaisEficienteResponse maisEficiente = relatorio.droneMaisEficiente() == null
                    ? null
                    : DroneMaisEficienteResponse.from(relatorio.droneMaisEficiente());
            return new RelatorioOperacionalResponse(relatorio.tempoMedioPorEntrega(), maisEficiente);
        }
    }
}
