package br.com.dti.drones;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

    private void createDrone(double capacity, double range) throws Exception {
        mockMvc.perform(post("/drones").contentType(APPLICATION_JSON)
                        .content("{\"capacidadeKg\":" + capacity + ",\"alcanceKm\":" + range + "}"))
                .andExpect(status().isCreated());
    }

    private void createOrder(double x, double y, double weight) throws Exception {
        mockMvc.perform(post("/pedidos").contentType(APPLICATION_JSON).content(
                        "{\"x\":" + x + ",\"y\":" + y + ",\"pesoKg\":" + weight + ",\"prioridade\":\"ALTA\"}"))
                .andExpect(status().isCreated());
    }
}
