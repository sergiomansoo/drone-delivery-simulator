package br.com.dti.drones.algorithm;

import br.com.dti.drones.domain.Pedido;
import br.com.dti.drones.domain.Point;
import br.com.dti.drones.domain.RotaViagem;
import br.com.dti.drones.domain.TrechoRota;
import br.com.dti.drones.domain.ZonaExclusao;
import br.com.dti.drones.exception.RotaBloqueadaException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

public final class PlanejadorRotaSegura {
    public static final double MARGEM_SEGURANCA_KM = 0.05;
    private static final Point BASE = new Point(0.0, 0.0);
    private static final int TAMANHO_MAXIMO_MALHA = 180;

    private final List<ZonaExclusao> zonas;
    private final Map<ChaveTrecho, TrechoRota> cache = new HashMap<>();

    public PlanejadorRotaSegura(List<ZonaExclusao> zonas) {
        this.zonas = List.copyOf(zonas);
    }

    public boolean pontoSeguro(Point ponto) {
        return zonas.stream().allMatch(zona -> distancia(ponto, zona.centro())
                > zona.raioKm() + MARGEM_SEGURANCA_KM + PlanningAlgorithm.EPSILON);
    }

    public boolean segmentoSeguro(Point origem, Point destino) {
        return zonas.stream().allMatch(zona -> segmentoSeguro(origem, destino, zona));
    }

    public TrechoRota calcularTrecho(Point origem, Point destino) {
        ChaveTrecho chave = new ChaveTrecho(origem, destino);
        return cache.computeIfAbsent(chave, ignored -> calcularTrechoSemCache(origem, destino));
    }

    public RotaViagem calcularViagem(List<Pedido> pedidos) {
        if (pedidos == null || pedidos.isEmpty()) {
            throw new IllegalArgumentException("rota deve possuir ao menos um pedido");
        }
        List<TrechoRota> trechos = new ArrayList<>();
        Point origem = BASE;
        for (Pedido pedido : pedidos) {
            trechos.add(calcularTrecho(origem, pedido.destino()));
            origem = pedido.destino();
        }
        trechos.add(calcularTrecho(origem, BASE));
        return new RotaViagem(trechos, trechos.stream().mapToDouble(TrechoRota::distanciaKm).sum());
    }

    private TrechoRota calcularTrechoSemCache(Point origem, Point destino) {
        if (!pontoSeguro(origem) || !pontoSeguro(destino)) {
            throw new RotaBloqueadaException("Origem ou destino está em uma zona de exclusão aérea.");
        }
        if (segmentoSeguro(origem, destino)) {
            return criarTrecho(origem, destino, List.of(origem, destino));
        }
        List<Point> pontos = buscarDesvio(origem, destino);
        return criarTrecho(origem, destino, pontos);
    }

    private List<Point> buscarDesvio(Point origem, Point destino) {
        Limites limites = limitesPara(origem, destino, zonasRelevantes(origem, destino));
        Map<No, Double> custoPorNo = new HashMap<>();
        Map<No, No> anterior = new HashMap<>();
        PriorityQueue<EntradaFila> abertos = new PriorityQueue<>(Comparator
                .comparingDouble(EntradaFila::estimativaTotal)
                .thenComparingDouble(EntradaFila::custo)
                .thenComparingInt(entrada -> entrada.no().coluna())
                .thenComparingInt(entrada -> entrada.no().linha()));

        for (int coluna = 0; coluna < limites.colunas(); coluna++) {
            for (int linha = 0; linha < limites.linhas(); linha++) {
                No no = new No(coluna, linha);
                Point ponto = limites.ponto(no);
                if (pontoSeguro(ponto) && segmentoSeguro(origem, ponto)) {
                    registrarMelhorCaminho(no, null, distancia(origem, ponto), destino, limites,
                            custoPorNo, anterior, abertos);
                }
            }
        }

        while (!abertos.isEmpty()) {
            EntradaFila atual = abertos.remove();
            double custoAtual = custoPorNo.getOrDefault(atual.no(), Double.POSITIVE_INFINITY);
            if (atual.custo() > custoAtual + PlanningAlgorithm.EPSILON) {
                continue;
            }
            Point pontoAtual = limites.ponto(atual.no());
            if (segmentoSeguro(pontoAtual, destino)) {
                return simplificar(reconstruirCaminho(origem, destino, atual.no(), anterior, limites));
            }
            for (int deslocamentoColuna = -1; deslocamentoColuna <= 1; deslocamentoColuna++) {
                for (int deslocamentoLinha = -1; deslocamentoLinha <= 1; deslocamentoLinha++) {
                    if (deslocamentoColuna == 0 && deslocamentoLinha == 0) {
                        continue;
                    }
                    No vizinho = new No(atual.no().coluna() + deslocamentoColuna,
                            atual.no().linha() + deslocamentoLinha);
                    if (!limites.contem(vizinho)) {
                        continue;
                    }
                    Point pontoVizinho = limites.ponto(vizinho);
                    if (!pontoSeguro(pontoVizinho) || !segmentoSeguro(pontoAtual, pontoVizinho)) {
                        continue;
                    }
                    registrarMelhorCaminho(vizinho, atual.no(), custoAtual + distancia(pontoAtual, pontoVizinho),
                            destino, limites, custoPorNo, anterior, abertos);
                }
            }
        }
        throw new RotaBloqueadaException("Não existe rota segura entre os pontos informados.");
    }

    private void registrarMelhorCaminho(No no, No origem, double novoCusto, Point destino, Limites limites,
                                        Map<No, Double> custoPorNo, Map<No, No> anterior,
                                        PriorityQueue<EntradaFila> abertos) {
        double custoAtual = custoPorNo.getOrDefault(no, Double.POSITIVE_INFINITY);
        if (novoCusto + PlanningAlgorithm.EPSILON >= custoAtual) {
            return;
        }
        custoPorNo.put(no, novoCusto);
        if (origem == null) {
            anterior.remove(no);
        } else {
            anterior.put(no, origem);
        }
        double estimativa = novoCusto + distancia(limites.ponto(no), destino);
        abertos.add(new EntradaFila(no, novoCusto, estimativa));
    }

    private List<Point> reconstruirCaminho(Point origem, Point destino, No ultimoNo, Map<No, No> anterior,
                                            Limites limites) {
        List<Point> invertido = new ArrayList<>();
        for (No atual = ultimoNo; atual != null; atual = anterior.get(atual)) {
            invertido.add(limites.ponto(atual));
        }
        List<Point> caminho = new ArrayList<>();
        caminho.add(origem);
        for (int indice = invertido.size() - 1; indice >= 0; indice--) {
            Point ponto = invertido.get(indice);
            if (!ponto.equals(caminho.getLast())) {
                caminho.add(ponto);
            }
        }
        if (!destino.equals(caminho.getLast())) {
            caminho.add(destino);
        }
        return caminho;
    }

    private List<Point> simplificar(List<Point> caminho) {
        List<Point> simplificado = new ArrayList<>();
        int indiceAtual = 0;
        simplificado.add(caminho.getFirst());
        while (indiceAtual < caminho.size() - 1) {
            int proximo = caminho.size() - 1;
            while (proximo > indiceAtual + 1 && !segmentoSeguro(caminho.get(indiceAtual), caminho.get(proximo))) {
                proximo--;
            }
            simplificado.add(caminho.get(proximo));
            indiceAtual = proximo;
        }
        return simplificado;
    }

    private List<ZonaExclusao> zonasRelevantes(Point origem, Point destino) {
        List<ZonaExclusao> bloqueadoras = zonas.stream()
                .filter(zona -> !segmentoSeguro(origem, destino, zona))
                .toList();
        double maiorRaioBloqueador = bloqueadoras.stream()
                .mapToDouble(zona -> zona.raioKm() + MARGEM_SEGURANCA_KM)
                .max()
                .orElse(0.0);
        double corredorDeDesvio = 2.0 * maiorRaioBloqueador + MARGEM_SEGURANCA_KM;
        return zonas.stream()
                .filter(zona -> distanciaDoCentroAoSegmento(zona.centro(), origem, destino)
                        <= zona.raioKm() + MARGEM_SEGURANCA_KM + corredorDeDesvio)
                .toList();
    }

    private Limites limitesPara(Point origem, Point destino, List<ZonaExclusao> zonasRelevantes) {
        double minX = Math.min(origem.x(), destino.x());
        double maxX = Math.max(origem.x(), destino.x());
        double minY = Math.min(origem.y(), destino.y());
        double maxY = Math.max(origem.y(), destino.y());
        for (ZonaExclusao zona : zonasRelevantes) {
            double raio = zona.raioKm() + MARGEM_SEGURANCA_KM;
            minX = Math.min(minX, zona.centro().x() - raio);
            maxX = Math.max(maxX, zona.centro().x() + raio);
            minY = Math.min(minY, zona.centro().y() - raio);
            maxY = Math.max(maxY, zona.centro().y() + raio);
        }
        double extensao = Math.max(maxX - minX, maxY - minY);
        double passo = Math.max(0.05, extensao / TAMANHO_MAXIMO_MALHA);
        double folga = 3.0 * passo;
        minX -= folga;
        maxX += folga;
        minY -= folga;
        maxY += folga;
        int colunas = Math.max(2, (int) Math.ceil((maxX - minX) / passo) + 1);
        int linhas = Math.max(2, (int) Math.ceil((maxY - minY) / passo) + 1);
        return new Limites(minX, minY, passo, colunas, linhas);
    }

    private TrechoRota criarTrecho(Point origem, Point destino, List<Point> pontos) {
        return new TrechoRota(origem, destino, pontos, TrechoRota.distanciaDosPontos(pontos));
    }

    private double distanciaDoCentroAoSegmento(Point centro, Point origem, Point destino) {
        double diferencaX = destino.x() - origem.x();
        double diferencaY = destino.y() - origem.y();
        double comprimentoQuadrado = diferencaX * diferencaX + diferencaY * diferencaY;
        if (comprimentoQuadrado <= PlanningAlgorithm.EPSILON) {
            return distancia(centro, origem);
        }
        double projetado = ((centro.x() - origem.x()) * diferencaX + (centro.y() - origem.y()) * diferencaY)
                / comprimentoQuadrado;
        double parametro = Math.max(0.0, Math.min(1.0, projetado));
        Point pontoMaisProximo = new Point(origem.x() + parametro * diferencaX, origem.y() + parametro * diferencaY);
        return distancia(centro, pontoMaisProximo);
    }

    private boolean segmentoSeguro(Point origem, Point destino, ZonaExclusao zona) {
        return distanciaDoCentroAoSegmento(zona.centro(), origem, destino)
                > zona.raioKm() + MARGEM_SEGURANCA_KM + PlanningAlgorithm.EPSILON;
    }

    private double distancia(Point primeiro, Point segundo) {
        return Math.hypot(segundo.x() - primeiro.x(), segundo.y() - primeiro.y());
    }

    private record ChaveTrecho(Point origem, Point destino) {
    }

    private record No(int coluna, int linha) {
    }

    private record EntradaFila(No no, double custo, double estimativaTotal) {
    }

    private record Limites(double minX, double minY, double passo, int colunas, int linhas) {
        private boolean contem(No no) {
            return no.coluna() >= 0 && no.coluna() < colunas && no.linha() >= 0 && no.linha() < linhas;
        }

        private Point ponto(No no) {
            return new Point(minX + no.coluna() * passo, minY + no.linha() * passo);
        }
    }
}
