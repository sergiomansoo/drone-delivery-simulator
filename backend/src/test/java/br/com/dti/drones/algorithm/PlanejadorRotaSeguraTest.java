package br.com.dti.drones.algorithm;

import br.com.dti.drones.domain.Point;
import br.com.dti.drones.domain.TrechoRota;
import br.com.dti.drones.domain.ZonaExclusao;
import br.com.dti.drones.exception.RotaBloqueadaException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.data.Offset.offset;

class PlanejadorRotaSeguraTest {

    @Test
    void keepsTheDirectRouteWhenNoZoneBlocksTheSegment() {
        PlanejadorRotaSegura roteador = new PlanejadorRotaSegura(
                List.of(new ZonaExclusao(1, new Point(5, 3), 1)));

        TrechoRota trecho = roteador.calcularTrecho(new Point(0, 0), new Point(10, 0));

        assertThat(trecho.distanciaKm()).isEqualTo(10.0);
        assertThat(trecho.pontos()).containsExactly(new Point(0, 0), new Point(10, 0));
    }

    @Test
    void createsOnlySafeSegmentsWhenAZoneBlocksTheDirectRoute() {
        PlanejadorRotaSegura roteador = new PlanejadorRotaSegura(
                List.of(new ZonaExclusao(1, new Point(5, 0), 1)));

        TrechoRota trecho = roteador.calcularTrecho(new Point(0, 0), new Point(10, 0));

        assertThat(trecho.distanciaKm()).isGreaterThan(10.0);
        assertThat(trecho.pontos()).hasSizeGreaterThan(2);
        for (int indice = 1; indice < trecho.pontos().size(); indice++) {
            assertThat(roteador.segmentoSeguro(trecho.pontos().get(indice - 1), trecho.pontos().get(indice))).isTrue();
        }
    }

    @Test
    void findsADetourAroundMoreThanOneZone() {
        PlanejadorRotaSegura roteador = new PlanejadorRotaSegura(List.of(
                new ZonaExclusao(1, new Point(3, 0), 0.75),
                new ZonaExclusao(2, new Point(7, 0), 0.75)));

        TrechoRota trecho = roteador.calcularTrecho(new Point(0, 0), new Point(10, 0));

        assertThat(trecho.distanciaKm()).isGreaterThan(10.0);
        assertThat(trecho.pontos()).hasSizeGreaterThan(2);
    }

    @Test
    void ignoresADistantZoneWhenChoosingTheGridResolutionForALocalDetour() {
        Point origem = new Point(0, 0);
        Point destino = new Point(10, 0);
        ZonaExclusao bloqueioLocal = new ZonaExclusao(1, new Point(5, 0), 1);
        TrechoRota rotaLocal = new PlanejadorRotaSegura(List.of(bloqueioLocal)).calcularTrecho(origem, destino);
        TrechoRota rotaComZonaRemota = new PlanejadorRotaSegura(List.of(bloqueioLocal,
                new ZonaExclusao(2, new Point(1_000_000, 1_000_000), 1))).calcularTrecho(origem, destino);

        assertThat(rotaComZonaRemota.distanciaKm()).isCloseTo(rotaLocal.distanciaKm(), offset(0.1));
    }

    @Test
    void rejectsAnEndpointInsideTheEffectiveZone() {
        PlanejadorRotaSegura roteador = new PlanejadorRotaSegura(
                List.of(new ZonaExclusao(1, new Point(0, 0), 1)));

        assertThatThrownBy(() -> roteador.calcularTrecho(new Point(0, 0), new Point(10, 0)))
                .isInstanceOf(RotaBloqueadaException.class)
                .hasMessageContaining("zona de exclus");
    }
}
