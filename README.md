# Simulador de Encomendas em Drone

API REST para planejar entregas de encomendas por drones. O projeto foi implementado como MVP para o desafio técnico da dti digital, respeitando capacidade de carga, alcance, coordenadas 2D e prioridade.

## Tecnologias

- Java 21 ou superior
- Spring Boot 3.5
- Maven
- Swagger/OpenAPI (springdoc)
- JUnit 5 e MockMvc

## Pré-requisitos

- JDK 21+ instalado (`java -version`)
- Maven 3.9+ instalado (`mvn -version`)

## Executar a aplicação

```powershell
mvn spring-boot:run
```

Depois de iniciada, a API fica disponível em `http://localhost:8080` e a documentação interativa em:

- `http://localhost:8080/swagger-ui/index.html`
- `http://localhost:8080/v3/api-docs`

## Executar os testes

```powershell
mvn test
```

## Endpoints

| Método | Rota | Descrição |
| --- | --- | --- |
| `POST` | `/drones` | Cadastra um drone. |
| `GET` | `/drones` | Lista a frota e suas filas de viagens. |
| `POST` | `/pedidos` | Cadastra um pedido viável para a frota atual. |
| `GET` | `/pedidos` | Lista os pedidos e seus estados. |
| `POST` | `/planejamentos` | Cria um planejamento em lote para pedidos pendentes. |
| `GET` | `/planejamentos/{id}` | Consulta um planejamento já criado. |

### Exemplo de fluxo

Cadastre uma frota:

```http
POST /drones
Content-Type: application/json

{
  "capacidadeKg": 5.0,
  "alcanceKm": 30.0
}
```

Cadastre pedidos:

```http
POST /pedidos
Content-Type: application/json

{
  "x": 3.0,
  "y": 4.0,
  "pesoKg": 2.0,
  "prioridade": "ALTA"
}
```

```http
POST /pedidos
Content-Type: application/json

{
  "x": 4.0,
  "y": 4.0,
  "pesoKg": 3.0,
  "prioridade": "BAIXA"
}
```

Crie o planejamento:

```http
POST /planejamentos
```

Resposta resumida:

```json
{
  "id": 1,
  "pedidosConsiderados": [1, 2],
  "viagens": [
    {
      "id": 1,
      "droneId": 1,
      "pesoTotalKg": 5.0,
      "distanciaTotalKm": 11.656854249,
      "pedidos": [
        { "id": 1, "x": 3.0, "y": 4.0, "pesoKg": 2.0, "prioridade": "ALTA", "status": "PLANEJADO" },
        { "id": 2, "x": 4.0, "y": 4.0, "pesoKg": 3.0, "prioridade": "BAIXA", "status": "PLANEJADO" }
      ]
    }
  ],
  "filasPorDrone": { "1": [1] }
}
```

## Regras de domínio e premissas

- A única base fica em `(0,0)`.
- A cidade usa uma malha de coordenadas 2D; coordenadas negativas são válidas.
- A distância é euclidiana: `sqrt((x2-x1)^2 + (y2-y1)^2)`.
- Toda viagem começa na base, visita um ou mais clientes e retorna à base. O retorno entra no cálculo de alcance.
- Drones possuem capacidade e alcance próprios, ambos finitos e maiores que zero.
- Pedidos possuem peso finito e positivo, prioridade `BAIXA`, `MEDIA` ou `ALTA` e iniciam em `PENDENTE`.
- Um pedido é aceito apenas se algum drone já cadastrado puder realizar sozinho a rota completa respeitando peso e alcance. Caso contrário a API retorna `422 PEDIDO_INVIAVEL`.
- Cada requisição aceita em `POST /pedidos` cria um pedido independente, inclusive quando os dados são idênticos.
- Valores numéricos usam tolerância `EPSILON = 1e-9` nas comparações de capacidade e alcance.

## Planejamento e algoritmo

O planejamento é disparado sob demanda por `POST /planejamentos` e captura um lote imutável de pedidos `PENDENTE`. Pedidos incluídos com sucesso passam para `PLANEJADO`; pedidos cadastrados durante o processamento permanecem para a próxima execução.

O algoritmo tem as seguintes etapas:

1. Ordena os pedidos por peso decrescente e, em empate, por ID crescente.
2. Para cada pedido, tenta todas as posições de todas as viagens abertas usando inserção mais barata.
3. Descarta uma inserção se o novo peso ou a rota completa não forem suportados por pelo menos um drone.
4. Escolhe a viagem pelo Best Fit: menor sobra de capacidade entre os drones compatíveis, depois menor acréscimo de distância e menor ID da viagem.
5. Depois de formar os grupos, atribui drones às viagens em ordem de criação: menor fila, menor sobra de capacidade, menor sobra de alcance e menor ID.

A prioridade **não** interfere na ordenação nem cria uma viagem extra. Ela só decide empates reais entre posições de rota equivalentes; em seguida, IDs tornam o resultado determinístico.

O método é uma heurística Best Fit Decreasing com inserção mais barata. Ele tenta reduzir a quantidade de viagens, mas **não garante o mínimo global matemático**, nem a menor distância global ou o menor tempo total.

## Concorrência, consistência e erros

Somente um planejamento pode rodar por vez. A aplicação obtém exclusão mútua, captura os pedidos pendentes, calcula todo o resultado e só então publica o planejamento e altera os estados. Se o cálculo falhar, não há planejamento parcial e o lote permanece pendente.

Os erros têm formato consistente:

```json
{
  "status": 422,
  "codigo": "PEDIDO_INVIAVEL",
  "mensagem": "Nenhum drone cadastrado suporta o peso e o percurso completo.",
  "detalhes": []
}
```

Os principais status são `400` para entrada estruturalmente inválida, `404` para planejamento inexistente, `409` para conflito de planejamento e `422` para pedido válido, mas inviável operacionalmente.

## Armazenamento e itens fora do escopo

Todos os dados ficam somente em memória e são perdidos ao reiniciar a aplicação. O MVP não implementa banco de dados, JPA, autenticação, atualização/remoção de recursos, frontend, dashboard, bateria, recarga automática, obstáculos, A*, tempo de voo, threads de execução, WebSocket, máquina de estados de drone ou otimização exata.

## Evoluções futuras

- Persistência em banco de dados.
- Gestão de execução em tempo real e estados do drone.
- Obstáculos, zonas de exclusão e cálculo de rotas avançado.
- Métricas de tempo/bateria e uma interface de acompanhamento.
- Otimização exata para cenários de menor escala.
