package br.com.dti.drones.domain;

import java.util.Objects;

public record ZonaExclusao(long id, Point centro, double raioKm) {

    public ZonaExclusao {
        if (id <= 0) {
            throw new IllegalArgumentException("id da zona deve ser maior que zero");
        }
        centro = Objects.requireNonNull(centro, "centro é obrigatório");
        if (!Double.isFinite(raioKm) || raioKm <= 0.0) {
            throw new IllegalArgumentException("raioKm deve ser finito e maior que zero");
        }
    }

    public boolean contem(Point ponto, double margemKm) {
        if (!Double.isFinite(margemKm) || margemKm < 0.0) {
            throw new IllegalArgumentException("margemKm deve ser finita e não negativa");
        }
        return Math.hypot(ponto.x() - centro.x(), ponto.y() - centro.y()) <= raioKm + margemKm;
    }
}
