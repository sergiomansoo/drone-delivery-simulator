package br.com.dti.drones.controller;

import br.com.dti.drones.dto.ApiModels;
import br.com.dti.drones.service.DeliveryService;
import br.com.dti.drones.simulation.SimulationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.IntStream;

@RestController
@Tag(name = "Simulador de drones", description = "Cadastro de frota, pedidos e planejamento heurístico de viagens")
public class DeliveryController {
    private final DeliveryService service;
    private final SimulationService simulationService;

    public DeliveryController(DeliveryService service, SimulationService simulationService) {
        this.service = service;
        this.simulationService = simulationService;
    }

    @PostMapping("/drones")
    @Operation(summary = "Cadastra um drone")
    public ResponseEntity<ApiModels.DroneResponse> criarDrone(@Valid @RequestBody ApiModels.DroneRequest request) {
        var drone = service.criarDrone(request.capacidadeKg(), request.alcanceKm());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiModels.DroneResponse.from(drone, List.of()));
    }

    @GetMapping("/drones")
    @Operation(summary = "Lista a frota cadastrada")
    public List<ApiModels.DroneResponse> listarDrones() {
        return service.listarDrones().stream()
                .map(drone -> ApiModels.DroneResponse.from(drone, service.viagensDoDrone(drone.id())))
                .toList();
    }

    @PostMapping("/zonas-exclusao")
    @Operation(summary = "Cadastra uma zona circular de exclusao aerea")
    public ResponseEntity<ApiModels.ZonaExclusaoResponse> criarZonaExclusao(
            @Valid @RequestBody ApiModels.ZonaExclusaoRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiModels.ZonaExclusaoResponse.from(
                service.criarZona(request.x(), request.y(), request.raioKm())));
    }

    @GetMapping("/zonas-exclusao")
    @Operation(summary = "Lista as zonas de exclusao aerea")
    public List<ApiModels.ZonaExclusaoResponse> listarZonasExclusao() {
        return service.listarZonas().stream().map(ApiModels.ZonaExclusaoResponse::from).toList();
    }

    @DeleteMapping("/zonas-exclusao/{id}")
    @Operation(summary = "Remove uma zona de exclusao aerea")
    public ResponseEntity<Void> removerZonaExclusao(@PathVariable long id) {
        service.removerZona(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/pedidos")
    @Operation(summary = "Cadastra um pedido viável para a frota atual")
    public ResponseEntity<ApiModels.PedidoResponse> criarPedido(@Valid @RequestBody ApiModels.PedidoRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiModels.PedidoResponse.from(
                service.criarPedido(request.x(), request.y(), request.pesoKg(), request.prioridade())));
    }

    @GetMapping("/pedidos")
    @Operation(summary = "Lista pedidos e seus estados")
    public List<ApiModels.PedidoResponse> listarPedidos() {
        return service.listarPedidos().stream().map(ApiModels.PedidoResponse::from).toList();
    }

    @GetMapping("/fila-entregas")
    @Operation(summary = "Lista os pedidos pendentes na ordem de prioridade e chegada")
    public List<ApiModels.FilaEntregaResponse> listarFilaDeEntrega() {
        var fila = service.listarFilaDeEntrega();
        return IntStream.range(0, fila.size())
                .mapToObj(indice -> ApiModels.FilaEntregaResponse.from(indice + 1, fila.get(indice)))
                .toList();
    }

    @GetMapping("/viagens")
    @Operation(summary = "Lista todas as viagens planejadas e seu estado operacional")
    public List<ApiModels.ViagemConsultaResponse> listarViagens() {
        return service.listarViagens().stream().map(ApiModels.ViagemConsultaResponse::from).toList();
    }

    @GetMapping("/relatorio/operacional")
    @Operation(summary = "Consulta o tempo médio estimado por entrega e o drone mais eficiente")
    public ApiModels.RelatorioOperacionalResponse relatorioOperacional() {
        return ApiModels.RelatorioOperacionalResponse.from(service.gerarRelatorioOperacional());
    }

    @GetMapping("/viagens/{id}")
    @Operation(summary = "Consulta uma viagem planejada")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Viagem encontrada"),
            @ApiResponse(responseCode = "404", description = "Viagem não encontrada")
    })
    public ApiModels.ViagemConsultaResponse buscarViagem(@PathVariable long id) {
        return ApiModels.ViagemConsultaResponse.from(service.buscarViagem(id));
    }

    @PostMapping("/planejamentos")
    @Operation(summary = "Cria um planejamento em lote para os pedidos pendentes")
    public ResponseEntity<ApiModels.PlanejamentoResponse> criarPlanejamento() {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiModels.PlanejamentoResponse.from(service.criarPlanejamento()));
    }

    @GetMapping("/planejamentos/{id}")
    @Operation(summary = "Consulta um planejamento")
    public ApiModels.PlanejamentoResponse buscarPlanejamento(@PathVariable long id) {
        return ApiModels.PlanejamentoResponse.from(service.buscarPlanejamento(id));
    }

    @GetMapping("/drones/status")
    @Operation(summary = "Consulta o estado operacional e a próxima transição de cada drone")
    public ApiModels.SimulationStatusResponse statusDrones() {
        return ApiModels.SimulationStatusResponse.from(simulationService.status());
    }

    @PostMapping("/simulacao/iniciar")
    @Operation(summary = "Inicia todas as primeiras viagens de drones ociosos que tenham fila")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Drones prontos iniciados"),
            @ApiResponse(responseCode = "409", description = "Não há drones ociosos com viagem planejada")
    })
    public ApiModels.SimulationStatusResponse iniciarTodos() {
        return ApiModels.SimulationStatusResponse.from(simulationService.iniciarTodos());
    }

    @PostMapping("/drones/{id}/simulacao/iniciar")
    @Operation(summary = "Inicia a próxima viagem planejada de um drone específico")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Próxima viagem iniciada"),
            @ApiResponse(responseCode = "404", description = "Drone não encontrado"),
            @ApiResponse(responseCode = "409", description = "Drone ocupado ou sem viagem planejada")
    })
    public ApiModels.SimulationStatusResponse iniciarDrone(@PathVariable long id) {
        return ApiModels.SimulationStatusResponse.from(simulationService.iniciarDrone(id));
    }
}
