package br.com.dti.drones.domain;

import java.util.List;
import java.util.Objects;

public record TrechoRota(Point origem, Point destino, List<Point> pontos, double distanciaKm) {

    private static final double EPSILON = 1e-9;

    public TrechoRota {
        origem = Objects.requireNonNull(origem, "origem é obrigatória");
        destino = Objects.requireNonNull(destino, "destino é obrigatório");
        pontos = List.copyOf(Objects.requireNonNull(pontos, "pontos são obrigatórios"));
        if (pontos.size() < 2 || !pontos.getFirst().equals(origem) || !pontos.getLast().equals(destino)) {
            throw new IllegalArgumentException("trecho deve começar na origem e terminar no destino");
        }
        if (!Double.isFinite(distanciaKm) || distanciaKm < 0.0) {
            throw new IllegalArgumentException("distanciaKm deve ser finita e não negativa");
        }
        double calculada = distanciaDosPontos(pontos);
        if (Math.abs(calculada - distanciaKm) > EPSILON) {
            throw new IllegalArgumentException("distanciaKm deve corresponder aos pontos da rota");
        }
    }

    public static double distanciaDosPontos(List<Point> pontos) {
        double distancia = 0.0;
        for (int indice = 1; indice < pontos.size(); indice++) {
            Point anterior = pontos.get(indice - 1);
            Point atual = pontos.get(indice);
            distancia += Math.hypot(atual.x() - anterior.x(), atual.y() - anterior.y());
        }
        return distancia;
    }
}
