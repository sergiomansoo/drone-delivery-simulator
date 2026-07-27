package br.com.dti.drones;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class SimulationApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void planningOnlyQueuesTripsAndFleetStartBeginsAutomaticExecution() throws Exception {
        createDrone(3, 20);
        createDrone(10, 50);
        createOrder(2, 0, 2);
        createOrder(15, 0, 9);

        mockMvc.perform(post("/planejamentos"))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/drones/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.drones[0].estado").value("IDLE"))
                .andExpect(jsonPath("$.drones[0].bateriaPercentual").value(100.0))
                .andExpect(jsonPath("$.drones[1].estado").value("IDLE"));

        mockMvc.perform(post("/simulacao/iniciar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.drones[0].estado").value("CARREGANDO"))
                .andExpect(jsonPath("$.drones[1].estado").value("CARREGANDO"));

        mockMvc.perform(post("/drones/{id}/simulacao/iniciar", 1L))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("DRONE_OCUPADO"));
    }

    @Test
    void returnsLaunchErrorsForUnknownDroneAndMissingTrips() throws Exception {
        mockMvc.perform(post("/simulacao/iniciar"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("NENHUM_DRONE_PRONTO"));

        mockMvc.perform(post("/drones/{id}/simulacao/iniciar", 9999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("DRONE_NAO_ENCONTRADO"));

        createDrone(5, 30);
        mockMvc.perform(post("/drones/{id}/simulacao/iniciar", 1L))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("DRONE_SEM_VIAGEM"));
    }

    @Test
    void listsAndFindsTripsWithTheirSimulationStatus() throws Exception {
        createDrone(5, 20);
        createOrder(5, 0, 2);
        mockMvc.perform(post("/planejamentos")).andExpect(status().isCreated());

        mockMvc.perform(get("/viagens"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].droneId").value(1))
                .andExpect(jsonPath("$[0].status").value("PLANEJADA"))
                .andExpect(jsonPath("$[0].bateriaNecessariaPercentual").value(50.0))
                .andExpect(jsonPath("$[0].tempoEstimadoEntrega").value(18.0))
                .andExpect(jsonPath("$[0].tempoCicloCompleto").value(23.0))
                .andExpect(jsonPath("$[0].pedidos[0].status").value("PLANEJADO"));

        mockMvc.perform(post("/drones/{id}/simulacao/iniciar", 1L))
                .andExpect(status().isOk());

        mockMvc.perform(get("/viagens/{id}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("EM_EXECUCAO"))
                .andExpect(jsonPath("$.tempoEstimadoEntrega").value(18.0))
                .andExpect(jsonPath("$.tempoCicloCompleto").value(23.0));
    }

    @Test
    void returnsNotFoundForUnknownTrip() throws Exception {
        mockMvc.perform(get("/viagens/{id}", 999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("VIAGEM_NAO_ENCONTRADA"));
    }

    @Test
    void returnsEmptyOperationalReportBeforeAnyTripIsConcluded() throws Exception {
        mockMvc.perform(get("/relatorio/operacional"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tempoMedioPorEntrega").doesNotExist())
                .andExpect(jsonPath("$.droneMaisEficiente").doesNotExist());
    }

    @Test
    void listsTheDeliveryQueueByPriorityAndRemovesOrdersAfterPlanning() throws Exception {
        createDrone(10, 50);
        createOrder(1, 0, 1, "BAIXA");
        createOrder(2, 0, 1, "ALTA");
        createOrder(3, 0, 1, "ALTA");

        mockMvc.perform(get("/fila-entregas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].posicao").value(1))
                .andExpect(jsonPath("$[0].pedidoId").value(2))
                .andExpect(jsonPath("$[0].prioridade").value("ALTA"))
                .andExpect(jsonPath("$[0].criadoEm").isString())
                .andExpect(jsonPath("$[1].pedidoId").value(3))
                .andExpect(jsonPath("$[2].pedidoId").value(1));

        mockMvc.perform(post("/planejamentos"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pedidosConsiderados[0]").value(2))
                .andExpect(jsonPath("$.pedidosConsiderados[1]").value(3))
                .andExpect(jsonPath("$.pedidosConsiderados[2]").value(1));

        mockMvc.perform(get("/fila-entregas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void plansAndExposesADetourAroundAnExclusionZone() throws Exception {
        createDrone(5, 50);

        mockMvc.perform(post("/zonas-exclusao").contentType(APPLICATION_JSON)
                        .content("{\"x\":5,\"y\":0,\"raioKm\":1}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));
        mockMvc.perform(get("/zonas-exclusao"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].x").value(5.0))
                .andExpect(jsonPath("$[0].raioKm").value(1.0));

        createOrder(10, 0, 1);
        mockMvc.perform(post("/planejamentos"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.viagens[0].distanciaTotalKm").isNumber())
                .andExpect(jsonPath("$.viagens[0].trechos[0].pontos.length()").value(org.hamcrest.Matchers.greaterThan(2)));
        mockMvc.perform(get("/viagens/{id}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.distanciaTotalKm").value(org.hamcrest.Matchers.greaterThan(20.0)))
                .andExpect(jsonPath("$.trechos[0].pontos.length()").value(org.hamcrest.Matchers.greaterThan(2)));

        mockMvc.perform(delete("/zonas-exclusao/{id}", 1L))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/zonas-exclusao/{id}", 99L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("ZONA_NAO_ENCONTRADA"));
    }

    @Test
    void rejectsZonesAndOrdersThatWouldPlaceActivePointsInsideTheExclusionArea() throws Exception {
        createDrone(5, 50);
        mockMvc.perform(post("/zonas-exclusao").contentType(APPLICATION_JSON)
                        .content("{\"x\":0,\"y\":0,\"raioKm\":1}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("BASE_EM_ZONA_EXCLUSA"));

        mockMvc.perform(post("/zonas-exclusao").contentType(APPLICATION_JSON)
                        .content("{\"x\":5,\"y\":0,\"raioKm\":1}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/pedidos").contentType(APPLICATION_JSON)
                        .content("{\"x\":5,\"y\":0,\"pesoKg\":1,\"prioridade\":\"ALTA\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("DESTINO_EM_ZONA_EXCLUSA"));
    }

    @Test
    void rejectsANewZoneThatWouldContainAnActiveOrderDestination() throws Exception {
        createDrone(5, 50);
        createOrder(10, 0, 1);

        mockMvc.perform(post("/zonas-exclusao").contentType(APPLICATION_JSON)
                        .content("{\"x\":10,\"y\":0,\"raioKm\":1}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("ZONA_CONTEM_DESTINO_ATIVO"));
    }

    private void createDrone(double capacity, double range) throws Exception {
        mockMvc.perform(post("/drones").contentType(APPLICATION_JSON)
                        .content("{\"capacidadeKg\":" + capacity + ",\"alcanceKm\":" + range + "}"))
                .andExpect(status().isCreated());
    }

    private void createOrder(double x, double y, double weight) throws Exception {
        createOrder(x, y, weight, "ALTA");
    }

    private void createOrder(double x, double y, double weight, String priority) throws Exception {
        mockMvc.perform(post("/pedidos").contentType(APPLICATION_JSON).content(
                        "{\"x\":" + x + ",\"y\":" + y + ",\"pesoKg\":" + weight + ",\"prioridade\":\"" + priority + "\"}"))
                .andExpect(status().isCreated());
    }
}
