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
| `POST` | `/zonas-exclusao` | Cadastra uma zona circular de exclusão aérea. |
| `GET` | `/zonas-exclusao` | Lista as zonas de exclusão cadastradas. |
| `DELETE` | `/zonas-exclusao/{id}` | Remove uma zona para planejamentos futuros. |
| `POST` | `/pedidos` | Cadastra um pedido viável para a frota atual. |
| `GET` | `/pedidos` | Lista os pedidos e seus estados. |
| `GET` | `/fila-entregas` | Lista pedidos pendentes por prioridade e ordem de chegada. |
| `GET` | `/viagens` | Lista viagens planejadas com status operacional. |
| `GET` | `/viagens/{id}` | Consulta uma viagem, seus pedidos atuais, drone, peso, distância, bateria e tempos estimados. |
| `POST` | `/planejamentos` | Cria um planejamento em lote para pedidos pendentes. |
| `GET` | `/planejamentos/{id}` | Consulta um planejamento já criado. |
| `GET` | `/drones/status` | Mostra o estado operacional, a viagem atual e a próxima transição. |
| `POST` | `/simulacao/iniciar` | Inicia a próxima viagem de todos os drones ociosos com fila. |
| `POST` | `/drones/{id}/simulacao/iniciar` | Inicia a próxima viagem de um drone específico. |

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

### Zonas de exclusão aérea

Uma zona é um círculo 2D fechado, cadastrado por centro e raio. O sistema mantém margem de segurança de 0,05 km: tocar a borda efetiva já exige desvio. Ao planejar, cada trecho da viagem é direto quando seguro ou recebe uma polilinha calculada por A* em malha adaptativa.

Uma zona não pode conter a base nem o destino de pedido ainda ativo. As rotas aprovadas ficam gravadas na viagem, com seus waypoints em `trechos`; assim, distância, bateria e tempos usam o mesmo desvio. Zonas criadas ou removidas não alteram viagens que já foram planejadas.

Exemplo: uma zona `{ "x": 5, "y": 0, "raioKm": 1 }` faz um voo da base até `(10,0)` contornar o círculo. A consulta da viagem mostra os pontos do desvio e uma distância maior que a linha reta.

## Planejamento e algoritmo

O planejamento é disparado sob demanda por `POST /planejamentos` e captura um lote imutável de pedidos `PENDENTE`. Pedidos incluídos com sucesso passam para `PLANEJADO`; pedidos cadastrados durante o processamento permanecem para a próxima execução.

O algoritmo recebe os pedidos na ordem da fila de entrega e tem as seguintes etapas:

1. A fila ordena os pedidos `PENDENTE` por `ALTA`, `MEDIA`, `BAIXA`; em empate, usa o horário de criação e depois o ID.
2. Para cada pedido, tenta todas as posições de todas as viagens abertas usando inserção mais barata.
3. Descarta uma inserção se o novo peso ou a rota completa não forem suportados por pelo menos um drone.
4. Escolhe a viagem pelo Best Fit: menor sobra de capacidade entre os drones compatíveis, depois menor acréscimo de distância e menor ID da viagem.
5. Depois de formar os grupos, atribui drones às viagens em ordem de criação: menor fila, menor sobra de capacidade, menor sobra de alcance e menor ID.

A prioridade ordena os pedidos pendentes que entram no próximo planejamento. Durante a escolha entre posições de rota equivalentes, ela continua decidindo empates reais; em seguida, IDs tornam o resultado determinístico.

O método é uma heurística Best Fit com inserção mais barata, alimentada pela fila priorizada. Ele tenta reduzir a quantidade de viagens, mas **não garante o mínimo global matemático**, nem a menor distância global ou o menor tempo total.

### Fila de entrega

`GET /fila-entregas` mostra somente os pedidos ainda `PENDENTE`, na ordem em que serão considerados no próximo planejamento: prioridade `ALTA`, `MEDIA`, `BAIXA`, depois horário de chegada e ID. A prioridade dá preferência ao pedido antes de ele ser planejado; ela não interrompe drones em voo, não altera viagens já publicadas e não impede o lançamento manual de uma viagem específica.

## Simulação automática em tempo real

O planejamento e a execução são operações separadas. `POST /planejamentos` somente calcula as rotas, marca os pedidos como `PLANEJADO` e coloca os IDs das viagens nas filas dos drones; ele nunca inicia uma entrega.

O lançamento é intencional e pode acontecer no momento escolhido pelo usuário:

- `POST /simulacao/iniciar` inicia uma viagem de cada drone `IDLE` que possua fila.
- `POST /drones/{id}/simulacao/iniciar` inicia somente a próxima viagem daquele drone.

Depois do lançamento, a aplicação controla as transições automaticamente por um único agendador Spring:

```text
IDLE → CARREGANDO → EM_VOO → ENTREGANDO → RETORNANDO → RECARREGANDO → IDLE
```

Os tempos iniciais estão em `src/main/resources/application.yml`: carregamento de 5 s, entrega de 3 s, velocidade de 1,0 km/s e recarga de 10% por segundo. Cada trecho de voo usa a distância segura persistida na rota, dividida pela velocidade. O projeto não usa `Thread.sleep` nem cria uma thread por drone; as tarefas são agendadas em uma única fila, enquanto um lock protege o estado quando um endpoint e um evento automático ocorrem ao mesmo tempo.

Cada drone inicia com 100% de bateria. Ao chegar ao destino de um trecho, sua bateria diminui em `distância do trecho / alcance do drone × 100`; carregamento e entrega não consomem bateria. A viagem só é iniciada se a carga atual cobrir seu percurso completo, e `GET /viagens` informa essa estimativa em `bateriaNecessariaPercentual`.

As consultas de viagem também retornam tempos em segundos, assumindo o lançamento com bateria cheia: `tempoEstimadoEntrega` vai do lançamento ao retorno à base; `tempoCicloCompleto` acrescenta a recarga necessária para o drone voltar a 100%.

Ao terminar uma viagem e retornar à base, ela passa para `CONCLUIDA`. Se o drone não estiver totalmente carregado, fica em `RECARREGANDO` até voltar a 100%; somente então ele retorna a `IDLE`. Uma rota com distância zero permanece `IDLE` diretamente. Em nenhum caso a próxima viagem é iniciada automaticamente: ela continua aguardando novo comando manual.

As viagens podem ser consultadas por `GET /viagens` ou `GET /viagens/{id}`. Elas passam por `PLANEJADA`, `EM_EXECUCAO` e `CONCLUIDA`; uma viagem só é concluída depois do retorno do drone à base.

Os pedidos evoluem assim:

```text
PENDENTE → PLANEJADO → EM_ENTREGA → ENTREGUE
```

### Demonstração no Swagger

1. Cadastre o drone A com 3 kg / 20 km e o drone B com 10 kg / 50 km.
2. Cadastre o pedido A em `(2,0)`, 2 kg, e o pedido B em `(15,0)`, 9 kg.
3. Chame `POST /planejamentos`: ambos permanecem `IDLE`.
4. Chame `POST /simulacao/iniciar`: ambos passam para `CARREGANDO`.
5. Após aproximadamente sete segundos, consulte `GET /drones/status`: o drone A estará `ENTREGANDO` e o drone B estará `EM_VOO`.
6. Consulte `GET /pedidos` para observar `EM_ENTREGA` e, depois, `ENTREGUE`.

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

Os principais status são `400` para entrada estruturalmente inválida, `404` para recurso inexistente, `409` para conflito operacional (por exemplo, drone ocupado ou bateria insuficiente) e `422` para pedido válido, mas inviável operacionalmente.

## Armazenamento e itens fora do escopo

Todos os dados ficam somente em memória e são perdidos ao reiniciar a aplicação. O projeto não implementa banco de dados, JPA, autenticação, frontend, dashboard, polígonos, altitude, obstáculos móveis, WebSocket ou otimização exata.

## Evoluções futuras

- Persistência em banco de dados.
- Zonas poligonais, altitude e obstáculos móveis.
- Métricas e uma interface de acompanhamento em tempo real.
- Otimização exata para cenários de menor escala.
