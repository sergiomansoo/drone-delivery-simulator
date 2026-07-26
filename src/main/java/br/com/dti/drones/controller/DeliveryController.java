package br.com.dti.drones.controller;

import br.com.dti.drones.dto.ApiModels;
import br.com.dti.drones.service.DeliveryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Tag(name = "Simulador de drones", description = "Cadastro de frota, pedidos e planejamento heurístico de viagens")
public class DeliveryController {
    private final DeliveryService service;

    public DeliveryController(DeliveryService service) {
        this.service = service;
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
}
