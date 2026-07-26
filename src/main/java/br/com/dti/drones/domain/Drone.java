package br.com.dti.drones.domain;

public record Drone(long id, double capacidadeKg, double alcanceKm) {

    public Drone {
        if (id <= 0) {
            throw new IllegalArgumentException("id deve ser maior que zero");
        }
        if (!Double.isFinite(capacidadeKg) || capacidadeKg <= 0) {
            throw new IllegalArgumentException("capacidadeKg deve ser finito e maior que zero");
        }
        if (!Double.isFinite(alcanceKm) || alcanceKm <= 0) {
            throw new IllegalArgumentException("alcanceKm deve ser finito e maior que zero");
        }
    }
}
