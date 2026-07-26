package br.com.dti.drones.domain;

public record Point(double x, double y) {

    public Point {
        if (!Double.isFinite(x) || !Double.isFinite(y)) {
            throw new IllegalArgumentException("coordenadas devem ser finitas");
        }
    }
}
