package br.com.dti.drones.algorithm;

import br.com.dti.drones.domain.Drone;
import br.com.dti.drones.domain.Pedido;
import br.com.dti.drones.domain.Planejamento;
import br.com.dti.drones.domain.Point;
import br.com.dti.drones.domain.Prioridade;
import br.com.dti.drones.domain.RotaViagem;
import br.com.dti.drones.domain.Viagem;
import br.com.dti.drones.exception.RotaBloqueadaException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.LongSupplier;

public final class PlanningAlgorithm {

    public static final double EPSILON = 1e-9;
    private static final Point BASE = new Point(0.0, 0.0);

    public Planejamento plan(long planejamentoId, List<Pedido> pendentes, List<Drone> frota,
                             LongSupplier proximoIdViagem) {
        return plan(planejamentoId, pendentes, frota, proximoIdViagem, new PlanejadorRotaSegura(List.of()));
    }

    public Planejamento plan(long planejamentoId, List<Pedido> pendentes, List<Drone> frota,
                             LongSupplier proximoIdViagem, PlanejadorRotaSegura roteador) {
        List<Pedido> ordenados = List.copyOf(pendentes);
        List<TripBuilder> abertas = new ArrayList<>();

        for (Pedido pedido : ordenados) {
            Candidate melhor = abertas.stream()
                    .map(viagem -> melhorInsercao(viagem, pedido, frota, roteador))
                    .flatMap(Optional::stream)
                    .min(this::compareCandidates)
                    .orElse(null);
            if (melhor == null) {
                List<Pedido> rota = List.of(pedido);
                RotaViagem rotaSegura = roteador.calcularViagem(rota);
                if (compatibleDrones(rotaSegura, pedido.pesoKg(), frota).isEmpty()) {
                    throw new IllegalStateException("pedido individualmente inviavel");
                }
                abertas.add(new TripBuilder(proximoIdViagem.getAsLong(), rota, rotaSegura));
            } else {
                melhor.viagem().replaceWith(melhor.rota(), melhor.rotaSegura());
            }
        }

        return atribuirDrones(planejamentoId, pendentes, abertas, frota);
    }

    public static double distance(Point origem, Point destino) {
        return Math.hypot(destino.x() - origem.x(), destino.y() - origem.y());
    }

    public static double totalDistance(List<Pedido> rota) {
        Point anterior = BASE;
        double total = 0.0;
        for (Pedido pedido : rota) {
            total += distance(anterior, pedido.destino());
            anterior = pedido.destino();
        }
        return total + distance(anterior, BASE);
    }

    private Optional<Candidate> melhorInsercao(TripBuilder viagem, Pedido pedido, List<Drone> frota,
                                               PlanejadorRotaSegura roteador) {
        List<Candidate> candidatas = new ArrayList<>();
        for (int indice = 0; indice <= viagem.rota().size(); indice++) {
            List<Pedido> rota = new ArrayList<>(viagem.rota());
            rota.add(indice, pedido);
            double novoPeso = viagem.pesoTotal() + pedido.pesoKg();
            try {
                RotaViagem rotaSegura = roteador.calcularViagem(rota);
                List<Drone> compativeis = compatibleDrones(rotaSegura, novoPeso, frota);
                if (!compativeis.isEmpty()) {
                    double menorSobra = compativeis.stream()
                            .mapToDouble(drone -> drone.capacidadeKg() - novoPeso).min().orElseThrow();
                    candidatas.add(new Candidate(viagem, List.copyOf(rota), rotaSegura, menorSobra,
                            rotaSegura.distanciaTotalKm() - viagem.distanciaTotal()));
                }
            } catch (RotaBloqueadaException ignored) {
                // Esta insercao nao e possivel; as demais posicoes continuam candidatas.
            }
        }
        return candidatas.stream().min(this::comparePositionCandidates);
    }

    private Planejamento atribuirDrones(long planejamentoId, List<Pedido> pendentes, List<TripBuilder> abertas,
                                        List<Drone> frota) {
        Map<Long, Integer> quantidadePorDrone = new HashMap<>();
        Map<Long, List<Long>> filas = new TreeMap<>();
        frota.stream().sorted(Comparator.comparingLong(Drone::id)).forEach(drone -> {
            quantidadePorDrone.put(drone.id(), 0);
            filas.put(drone.id(), new ArrayList<>());
        });

        List<Viagem> viagens = new ArrayList<>();
        abertas.stream().sorted(Comparator.comparingLong(TripBuilder::id)).forEach(aberta -> {
            List<Drone> compativeis = compatibleDrones(aberta.rotaSegura(), aberta.pesoTotal(), frota);
            Drone escolhido = compativeis.stream().min((primeiro, segundo) -> {
                int comparacao = Integer.compare(quantidadePorDrone.get(primeiro.id()), quantidadePorDrone.get(segundo.id()));
                if (comparacao != 0) return comparacao;
                comparacao = compareDouble(primeiro.capacidadeKg() - aberta.pesoTotal(), segundo.capacidadeKg() - aberta.pesoTotal());
                if (comparacao != 0) return comparacao;
                comparacao = compareDouble(primeiro.alcanceKm() - aberta.distanciaTotal(), segundo.alcanceKm() - aberta.distanciaTotal());
                if (comparacao != 0) return comparacao;
                return Long.compare(primeiro.id(), segundo.id());
            }).orElseThrow(() -> new IllegalStateException("viagem sem drone compativel"));
            quantidadePorDrone.compute(escolhido.id(), (id, quantidade) -> quantidade + 1);
            filas.get(escolhido.id()).add(aberta.id());
            viagens.add(new Viagem(aberta.id(), escolhido.id(), aberta.rota(), aberta.pesoTotal(),
                    aberta.distanciaTotal(), aberta.rotaSegura()));
        });

        Map<Long, List<Long>> filasImutaveis = new LinkedHashMap<>();
        filas.forEach((droneId, ids) -> filasImutaveis.put(droneId, List.copyOf(ids)));
        return new Planejamento(planejamentoId, pendentes.stream().map(Pedido::id).toList(), viagens, filasImutaveis);
    }

    private List<Drone> compatibleDrones(RotaViagem rota, double peso, List<Drone> frota) {
        double distancia = rota.distanciaTotalKm();
        return frota.stream()
                .filter(drone -> peso <= drone.capacidadeKg() + EPSILON && distancia <= drone.alcanceKm() + EPSILON)
                .toList();
    }

    private int compareCandidates(Candidate primeiro, Candidate segundo) {
        int comparacao = compareDouble(primeiro.sobraCapacidade(), segundo.sobraCapacidade());
        if (comparacao != 0) return comparacao;
        comparacao = compareDouble(primeiro.acrescimoDistancia(), segundo.acrescimoDistancia());
        if (comparacao != 0) return comparacao;
        return Long.compare(primeiro.viagem().id(), segundo.viagem().id());
    }

    private int comparePositionCandidates(Candidate primeiro, Candidate segundo) {
        int comparacao = compareDouble(primeiro.acrescimoDistancia(), segundo.acrescimoDistancia());
        if (comparacao != 0) return comparacao;
        comparacao = compareRoutePriority(primeiro.rota(), segundo.rota());
        if (comparacao != 0) return comparacao;
        return compareRouteIds(primeiro.rota(), segundo.rota());
    }

    private int compareRoutePriority(List<Pedido> primeira, List<Pedido> segunda) {
        for (int indice = 0; indice < primeira.size(); indice++) {
            int comparacao = Integer.compare(priorityRank(segunda.get(indice).prioridade()), priorityRank(primeira.get(indice).prioridade()));
            if (comparacao != 0) return comparacao;
        }
        return 0;
    }

    private int compareRouteIds(List<Pedido> primeira, List<Pedido> segunda) {
        for (int indice = 0; indice < primeira.size(); indice++) {
            int comparacao = Long.compare(primeira.get(indice).id(), segunda.get(indice).id());
            if (comparacao != 0) return comparacao;
        }
        return 0;
    }

    private int priorityRank(Prioridade prioridade) {
        return switch (prioridade) {
            case ALTA -> 3;
            case MEDIA -> 2;
            case BAIXA -> 1;
        };
    }

    private int compareDouble(double primeiro, double segundo) {
        if (Math.abs(primeiro - segundo) <= EPSILON) return 0;
        return Double.compare(primeiro, segundo);
    }

    private record Candidate(TripBuilder viagem, List<Pedido> rota, RotaViagem rotaSegura,
                             double sobraCapacidade, double acrescimoDistancia) {
    }

    private static final class TripBuilder {
        private final long id;
        private List<Pedido> rota;
        private RotaViagem rotaSegura;

        private TripBuilder(long id, List<Pedido> rota, RotaViagem rotaSegura) {
            this.id = id;
            this.rota = List.copyOf(rota);
            this.rotaSegura = rotaSegura;
        }

        long id() { return id; }
        List<Pedido> rota() { return rota; }
        RotaViagem rotaSegura() { return rotaSegura; }
        double pesoTotal() { return rota.stream().mapToDouble(Pedido::pesoKg).sum(); }
        double distanciaTotal() { return rotaSegura.distanciaTotalKm(); }
        void replaceWith(List<Pedido> novaRota, RotaViagem novaRotaSegura) {
            rota = List.copyOf(novaRota);
            rotaSegura = novaRotaSegura;
        }
    }
}
