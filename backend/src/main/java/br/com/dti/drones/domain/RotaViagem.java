package br.com.dti.drones.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public record RotaViagem(List<TrechoRota> trechos, double distanciaTotalKm) {

    private static final double EPSILON = 1e-9;
    private static final Point BASE = new Point(0.0, 0.0);

    public RotaViagem {
        trechos = List.copyOf(Objects.requireNonNull(trechos, "trechos são obrigatórios"));
        if (trechos.isEmpty()) {
            throw new IllegalArgumentException("rota deve possuir ao menos um trecho");
        }
        if (!Double.isFinite(distanciaTotalKm) || distanciaTotalKm < 0.0) {
            throw new IllegalArgumentException("distanciaTotalKm deve ser finita e não negativa");
        }
        for (int indice = 1; indice < trechos.size(); indice++) {
            if (!trechos.get(indice - 1).destino().equals(trechos.get(indice).origem())) {
                throw new IllegalArgumentException("trechos da rota devem ser contínuos");
            }
        }
        double calculada = trechos.stream().mapToDouble(TrechoRota::distanciaKm).sum();
        if (Math.abs(calculada - distanciaTotalKm) > EPSILON) {
            throw new IllegalArgumentException("distanciaTotalKm deve corresponder aos trechos");
        }
    }

    public static RotaViagem direta(List<Pedido> pedidos) {
        List<TrechoRota> trechos = new ArrayList<>();
        Point origem = BASE;
        for (Pedido pedido : pedidos) {
            trechos.add(direto(origem, pedido.destino()));
            origem = pedido.destino();
        }
        trechos.add(direto(origem, BASE));
        return new RotaViagem(trechos, trechos.stream().mapToDouble(TrechoRota::distanciaKm).sum());
    }

    private static TrechoRota direto(Point origem, Point destino) {
        List<Point> pontos = List.of(origem, destino);
        return new TrechoRota(origem, destino, pontos, TrechoRota.distanciaDosPontos(pontos));
    }
}
