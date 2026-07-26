package br.com.dti.drones.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PedidoTest {

    @Test
    void acceptsNegativeCoordinatesAndStartsPending() {
        assertDoesNotThrow(() -> new Pedido(1L, new Point(-2.0, 3.0), 1.0, Prioridade.BAIXA, StatusPedido.PENDENTE));
    }

    @Test
    void rejectsNonPositiveWeight() {
        assertThrows(IllegalArgumentException.class,
                () -> new Pedido(1L, new Point(0.0, 0.0), -1.0, Prioridade.ALTA, StatusPedido.PENDENTE));
    }

    @Test
    void rejectsNonFiniteCoordinates() {
        assertThrows(IllegalArgumentException.class, () -> new Point(Double.NaN, 0.0));
    }
}
