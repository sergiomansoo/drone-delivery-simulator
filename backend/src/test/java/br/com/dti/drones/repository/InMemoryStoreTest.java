package br.com.dti.drones.repository;

import br.com.dti.drones.domain.Pedido;
import br.com.dti.drones.domain.Point;
import br.com.dti.drones.domain.Prioridade;
import br.com.dti.drones.domain.StatusPedido;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryStoreTest {

    @Test
    void ordersPendingRequestsByPriorityThenArrivalThenId() {
        InMemoryStore store = new InMemoryStore();
        Instant dezHoras = Instant.parse("2026-01-01T10:00:00Z");
        store.save(new Pedido(1, new Point(1, 0), 1, Prioridade.BAIXA, StatusPedido.PENDENTE, dezHoras));
        store.save(new Pedido(2, new Point(2, 0), 1, Prioridade.ALTA, StatusPedido.PENDENTE, dezHoras.plusSeconds(2)));
        store.save(new Pedido(3, new Point(3, 0), 1, Prioridade.ALTA, StatusPedido.PENDENTE, dezHoras.plusSeconds(3)));
        store.save(new Pedido(4, new Point(4, 0), 1, Prioridade.ALTA, StatusPedido.PENDENTE, dezHoras.plusSeconds(3)));
        store.save(new Pedido(5, new Point(5, 0), 1, Prioridade.MEDIA, StatusPedido.PLANEJADO, dezHoras));

        assertThat(store.filaDeEntrega()).extracting(Pedido::id).containsExactly(2L, 3L, 4L, 1L);
        assertThat(store.pendingSnapshot()).extracting(Pedido::id).containsExactly(2L, 3L, 4L, 1L);
    }
}
