package br.com.dti.drones;

import br.com.dti.drones.algorithm.PlanningAlgorithm;
import br.com.dti.drones.domain.Drone;
import br.com.dti.drones.domain.Pedido;
import br.com.dti.drones.domain.Point;
import br.com.dti.drones.domain.Prioridade;
import br.com.dti.drones.domain.StatusPedido;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class DeliveryApplicationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void calculatesEuclideanDistanceAndIncludesReturnToBase() {
        Pedido pedido = new Pedido(1, new Point(3, 4), 1, Prioridade.ALTA, StatusPedido.PENDENTE);
        assertThat(PlanningAlgorithm.distance(new Point(0, 0), pedido.destino())).isEqualTo(5.0);
        assertThat(PlanningAlgorithm.totalDistance(List.of(pedido))).isEqualTo(10.0);
    }

    @Test
    void groupsCompatibleOrdersAndAssignsOneDrone() {
        PlanningAlgorithm algorithm = new PlanningAlgorithm();
        AtomicLong tripIds = new AtomicLong();
        var plan = algorithm.plan(1,
                List.of(
                        new Pedido(1, new Point(3, 4), 2, Prioridade.ALTA, StatusPedido.PENDENTE),
                        new Pedido(2, new Point(4, 4), 3, Prioridade.BAIXA, StatusPedido.PENDENTE)),
                List.of(new Drone(1, 5, 30)), tripIds::incrementAndGet);

        assertThat(plan.viagens()).hasSize(1);
        assertThat(plan.viagens().getFirst().pedidos()).extracting(Pedido::id).containsExactlyInAnyOrder(1L, 2L);
        assertThat(plan.viagens().getFirst().droneId()).isEqualTo(1L);
    }

    @Test
    void separatesOrdersWhenCombinedWeightExceedsCapacity() {
        PlanningAlgorithm algorithm = new PlanningAlgorithm();
        AtomicLong tripIds = new AtomicLong();
        var plan = algorithm.plan(1,
                List.of(
                        new Pedido(1, new Point(1, 0), 4, Prioridade.ALTA, StatusPedido.PENDENTE),
                        new Pedido(2, new Point(2, 0), 3, Prioridade.MEDIA, StatusPedido.PENDENTE)),
                List.of(new Drone(1, 5, 30)), tripIds::incrementAndGet);

        assertThat(plan.viagens()).hasSize(2);
        assertThat(plan.filasPorDrone().get(1L)).containsExactly(1L, 2L);
    }

    @Test
    void rejectsStructurallyInvalidDrone() throws Exception {
        mockMvc.perform(post("/drones").contentType(APPLICATION_JSON)
                        .content("{\"capacidadeKg\":0,\"alcanceKm\":35}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("ENTRADA_INVALIDA"));
    }

    @Test
    void rejectsOrderWhenNoDroneCanExecuteItsRoundTrip() throws Exception {
        mockMvc.perform(post("/pedidos").contentType(APPLICATION_JSON)
                        .content("{\"x\":3,\"y\":4,\"pesoKg\":1,\"prioridade\":\"ALTA\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("PEDIDO_INVIAVEL"));
    }

    @Test
    void acceptsNegativeCoordinatesAndKeepsIdenticalOrdersIndependent() throws Exception {
        createDrone(5, 30);
        String body = "{\"x\":-3,\"y\":4,\"pesoKg\":1,\"prioridade\":\"MEDIA\"}";
        mockMvc.perform(post("/pedidos").contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("PENDENTE"));
        mockMvc.perform(post("/pedidos").contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(2));
    }

    @Test
    void createsPlanningMarksOnlyCapturedOrdersAndExposesItById() throws Exception {
        createDrone(5, 30);
        createOrder(3, 4, 2, "ALTA");
        createOrder(4, 4, 3, "BAIXA");

        mockMvc.perform(post("/planejamentos"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.viagens.length()").value(1))
                .andExpect(jsonPath("$.viagens[0].pedidos[0].status").value("PLANEJADO"));
        mockMvc.perform(get("/pedidos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("PLANEJADO"));
        mockMvc.perform(get("/drones/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.drones[0].estado").value("IDLE"));
        mockMvc.perform(get("/planejamentos/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pedidosConsiderados.length()").value(2));
    }

    @Test
    void returnsConflictsForEmptyPlanningAndNotFoundForUnknownId() throws Exception {
        mockMvc.perform(post("/planejamentos"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("SEM_PEDIDOS_PENDENTES"));
        mockMvc.perform(get("/planejamentos/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("PLANEJAMENTO_NAO_ENCONTRADO"));
    }

    @Test
    void servesSwaggerUi() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    private void createDrone(double capacity, double range) throws Exception {
        mockMvc.perform(post("/drones").contentType(APPLICATION_JSON)
                .content("{\"capacidadeKg\":" + capacity + ",\"alcanceKm\":" + range + "}"))
                .andExpect(status().isCreated());
    }

    private void createOrder(double x, double y, double weight, String priority) throws Exception {
        mockMvc.perform(post("/pedidos").contentType(APPLICATION_JSON).content(
                        "{\"x\":" + x + ",\"y\":" + y + ",\"pesoKg\":" + weight + ",\"prioridade\":\"" + priority + "\"}"))
                .andExpect(status().isCreated());
    }
}
