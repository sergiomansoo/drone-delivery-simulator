package br.com.dti.drones.simulation;

public record EventoSimulacao(long droneId, long viagemId, int indicePedido,
                              TipoEventoSimulacao tipo) {
}
