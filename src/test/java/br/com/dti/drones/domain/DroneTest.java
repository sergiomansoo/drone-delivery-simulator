package br.com.dti.drones.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DroneTest {

    @Test
    void acceptsFinitePositiveCapacityAndRange() {
        assertDoesNotThrow(() -> new Drone(1L, 10.0, 35.0));
    }

    @Test
    void rejectsNonPositiveCapacity() {
        assertThrows(IllegalArgumentException.class, () -> new Drone(1L, 0.0, 35.0));
    }

    @Test
    void rejectsNonFiniteRange() {
        assertThrows(IllegalArgumentException.class, () -> new Drone(1L, 10.0, Double.POSITIVE_INFINITY));
    }
}
