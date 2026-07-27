package br.com.dti.drones.domain;

public record RelatorioOperacional(Double tempoMedioPorEntrega, DroneMaisEficiente droneMaisEficiente) {

    public record DroneMaisEficiente(long droneId, long entregasConcluidas, double tempoMedioPorEntrega) {
    }
}
