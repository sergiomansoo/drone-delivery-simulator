# Drone Delivery Simulator

Simulador completo de entregas por drones, desenvolvido para o desafio técnico da dti digital. O projeto combina uma API REST em Spring Boot com uma interface React para cadastrar a frota e os pedidos, planejar viagens, acompanhar a simulação em tempo real e visualizar indicadores operacionais.

> Os dados são armazenados apenas em memória. Reiniciar a API limpa drones, pedidos, viagens, zonas de exclusão e indicadores.

## O que foi implementado

- Cadastro de drones, pedidos e zonas circulares de exclusão aérea.
- Validação de capacidade, alcance, destino seguro e viabilidade de cada pedido.
- Fila de pedidos por prioridade (`ALTA`, `MEDIA`, `BAIXA`) e ordem de chegada.
- Planejamento sob demanda com uma heurística de **Best Fit** e inserção mais barata na rota.
- Rotas seguras que desviam automaticamente de zonas de exclusão com A* em malha adaptativa.
- Viagens separadas do lançamento: planejar não coloca nenhum drone em voo automaticamente.
- Simulação orientada a eventos, com bateria e os estados `IDLE → CARREGANDO → EM_VOO → ENTREGANDO → RETORNANDO → RECARREGANDO → IDLE`.
- Controle para lançar todos os drones prontos ou apenas a próxima viagem de um drone específico.
- Consulta de viagens, filas por drone, bateria necessária e tempos estimados de entrega e ciclo completo.
- Dashboard React responsivo em tema escuro/azul, com mapa operacional, fila, frota ao vivo, viagens e zonas aéreas.
- Indicadores de tempo médio por entrega e drone mais eficiente.
- Testes automatizados para as principais regras de domínio, endpoints, simulação e interface.

## Tecnologias

| Camada | Tecnologias |
| --- | --- |
| Backend | Java 21+, Spring Boot 3.5, Maven, Springdoc/OpenAPI, JUnit 5 e MockMvc |
| Frontend | React 19, Vite, JavaScript, Tailwind CSS 4, React Router e Vitest |
| API | REST/JSON, documentação Swagger e armazenamento em memória |

## Estrutura do repositório

```text
.
├── backend/                  # API Spring Boot e testes unitários/integrados
│   └── src/main/resources/
│       └── application.yml   # Tempos e velocidade da simulação
├── frontend/                 # Dashboard React
│   ├── src/pages/            # Visão geral, drones, pedidos, planejamento e zonas
│   └── .env.example          # Modelo de URL da API
└── README.md                 # Documentação única do projeto
```

## Pré-requisitos

- JDK 21 ou superior (`java -version`)
- Maven 3.9 ou superior (`mvn -version`)
- Node.js 20.19 ou superior e npm (`node -v` e `npm -v`)

## Como executar localmente

Abra dois terminais na raiz do repositório.

### 1. Inicie o backend

```powershell
Set-Location backend
mvn spring-boot:run
```

A API estará disponível em `http://localhost:8080`.

- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- Especificação OpenAPI: `http://localhost:8080/v3/api-docs`

### 2. Inicie o frontend

Em outro terminal:

```powershell
Set-Location frontend
npm install
npm run dev
```

Abra `http://localhost:5173` no navegador. O backend permite requisições do frontend nessa origem.

### Configurar outra URL de API

O frontend usa `http://localhost:8080` por padrão. Para apontá-lo para outra API, crie `frontend/.env.local` a partir do modelo:

```powershell
Set-Location frontend
Copy-Item .env.example .env.local
```

Edite o arquivo criado:

```env
VITE_API_BASE_URL=http://localhost:8080
```

`frontend/.env.example` é versionado por ser apenas um modelo seguro. Arquivos `.env.local` não devem conter segredos no GitHub.

## Como usar a aplicação

1. Acesse **Drones** e cadastre a frota, informando capacidade em kg e alcance em km.
2. Acesse **Pedidos e fila** e cadastre destinos, pesos e prioridades.
3. Opcionalmente, crie zonas circulares em **Zonas aéreas**. Rotas que cruzariam essas zonas serão desviadas.
4. Em **Planejamento**, clique em **Planejar pedidos pendentes**. O sistema agrupa pedidos em viagens e associa cada viagem a um drone, mas ainda não inicia nenhum voo.
5. Na **Visão geral**, use **Iniciar todos os drones prontos** para lançar uma viagem de cada drone ocioso com fila. Na tela de drones também é possível iniciar somente um drone.
6. Acompanhe bateria, estado, pedido atual, próxima transição, fila, mapa e viagens. A interface atualiza os dados periodicamente.

## Fluxo operacional

```text
Pedidos PENDENTE
       │
       ▼
POST /planejamentos
       │
       ├── cria viagens e coloca-as nas filas dos drones
       └── pedidos passam para PLANEJADO
       │
       ▼
POST /simulacao/iniciar ou POST /drones/{id}/simulacao/iniciar
       │
       ▼
IDLE → CARREGANDO → EM_VOO → ENTREGANDO → RETORNANDO → RECARREGANDO → IDLE
       │
       └── pedidos: PENDENTE → PLANEJADO → EM_ENTREGA → ENTREGUE
```

O lançamento é sempre manual. Ao terminar uma viagem, o drone não inicia a próxima automaticamente; ela permanece na fila aguardando um novo comando.

## Regras de domínio e planejamento

### Base, coordenadas e viabilidade

- A base fica em `(0, 0)`.
- As coordenadas formam uma malha 2D e aceitam números decimais e negativos.
- A distância é euclidiana: `sqrt((x2 - x1)^2 + (y2 - y1)^2)`.
- Cada viagem sai da base, visita um ou mais destinos e retorna à base. O retorno entra no cálculo de alcance.
- Um pedido só é criado se pelo menos um drone cadastrado suportar, sozinho, seu peso e a rota completa de ida e volta.
- Capacidade, alcance e peso devem ser finitos e maiores que zero.

### Fila por prioridade

Somente pedidos `PENDENTE` aparecem em `GET /fila-entregas` e são considerados no próximo planejamento nesta ordem:

1. `ALTA`
2. `MEDIA`
3. `BAIXA`
4. Para a mesma prioridade: horário de criação e, depois, ID.

A prioridade organiza pedidos que ainda não foram planejados. Ela não interrompe drones em voo nem altera viagens já publicadas.

### Heurística de planejamento

Ao receber `POST /planejamentos`, o sistema captura um lote de pedidos pendentes e:

1. Processa os pedidos na ordem da fila.
2. Testa as posições possíveis de inserção em viagens abertas.
3. Descarta opções que ultrapassem peso, alcance ou rota segura de todos os drones disponíveis.
4. Escolhe a opção com menor sobra de capacidade (**Best Fit**) e, em empate, menor acréscimo de distância.
5. Associa drones às viagens por menor fila, menor sobra de capacidade, menor sobra de alcance e ID.

É uma heurística determinística para reduzir viagens; não é uma otimização global exata de distância ou quantidade de viagens.

### Zonas de exclusão aérea

Uma zona é um círculo definido por centro e raio. Existe margem de segurança de `0,05 km`: tocar a borda efetiva já exige desvio.

- A zona não pode conter a base nem o destino de um pedido ativo.
- Em trechos seguros, a rota é direta.
- Quando um trecho cruza a zona, o planejador registra uma polilinha calculada por A* para contorná-la.
- A rota segura fica persistida na viagem; distância, bateria e tempo usam os mesmos waypoints.
- Alterar zonas afeta planejamentos futuros, nunca viagens já planejadas.

### Bateria, tempos e estados

Cada drone inicia com 100% de bateria. Ao concluir um trecho de voo, o consumo é:

```text
consumo percentual = distância do trecho / alcance do drone × 100
```

O peso limita a capacidade do drone e influencia a viabilidade da viagem, mas não altera diretamente esta fórmula de bateria. Carregamento e entrega não consomem bateria.

Os tempos padrão podem ser ajustados em `backend/src/main/resources/application.yml`:

| Configuração | Valor padrão |
| --- | --- |
| Carregamento | 5 segundos |
| Entrega em cada destino | 3 segundos |
| Velocidade de voo | 1,0 km/s |
| Recarga | 10% por segundo |

Uma viagem só inicia se a bateria atual cobrir todo o percurso. Ao voltar à base, o drone recarrega até 100% antes de retornar a `IDLE`.

Cada viagem disponibiliza dois tempos estimados:

- `tempoEstimadoEntrega`: carregamento, voos, entregas e retorno à base.
- `tempoCicloCompleto`: `tempoEstimadoEntrega` acrescido da recarga necessária para voltar a 100%.

## Dashboard e indicadores

O frontend disponibiliza estas áreas:

| Área | O que permite acompanhar ou executar |
| --- | --- |
| Visão geral | Métricas, mapa esquemático, fila, frota ao vivo e lançamento de todos os drones prontos |
| Drones | Cadastro, capacidade, alcance, bateria, estado e lançamento individual |
| Pedidos e fila | Cadastro de pedidos, status e ordem de prioridade/chegada |
| Planejamento | Criação do planejamento, viagens geradas e filas por drone |
| Viagens | Detalhes de rota, pedidos, tempos, bateria e status operacional |
| Zonas aéreas | Cadastro e remoção de zonas de exclusão |

O dashboard mostra também:

- **Tempo médio por entrega:** soma dos tempos estimados das viagens concluídas dividida pela quantidade de pedidos entregues.
- **Drone mais eficiente:** drone com menor tempo médio estimado por pedido concluído; em empate, vence o que concluiu mais entregas e depois o menor ID.

Os dois indicadores ficam indisponíveis até existir ao menos uma viagem concluída.

## API REST

O Swagger UI é a forma mais prática de explorar todas as requisições e respostas. A tabela abaixo resume os endpoints.

| Método | Rota | Descrição |
| --- | --- | --- |
| `POST` | `/drones` | Cadastra um drone. |
| `GET` | `/drones` | Lista a frota e as filas de viagens. |
| `GET` | `/drones/status` | Lista estado, bateria, viagem atual e próxima transição. |
| `POST` | `/drones/{id}/simulacao/iniciar` | Inicia a próxima viagem de um drone. |
| `POST` | `/pedidos` | Cadastra um pedido viável. |
| `GET` | `/pedidos` | Lista pedidos e seus estados. |
| `GET` | `/fila-entregas` | Lista pedidos pendentes por prioridade e chegada. |
| `POST` | `/planejamentos` | Cria viagens para o lote atual de pedidos pendentes. |
| `GET` | `/planejamentos/{id}` | Consulta um planejamento criado. |
| `GET` | `/viagens` | Lista todas as viagens e seus dados operacionais. |
| `GET` | `/viagens/{id}` | Consulta uma viagem, sua rota, pedidos, tempos e bateria. |
| `POST` | `/simulacao/iniciar` | Inicia uma viagem de cada drone ocioso que tenha fila. |
| `GET` | `/relatorio/operacional` | Retorna os indicadores do dashboard. |
| `POST` | `/zonas-exclusao` | Cadastra uma zona aérea circular. |
| `GET` | `/zonas-exclusao` | Lista as zonas cadastradas. |
| `DELETE` | `/zonas-exclusao/{id}` | Remove uma zona para planejamentos futuros. |

### Exemplos de requisição

Cadastre dois drones com características diferentes:

```http
POST /drones
Content-Type: application/json

{
  "capacidadeKg": 5.0,
  "alcanceKm": 20.0
}
```

```http
POST /drones
Content-Type: application/json

{
  "capacidadeKg": 10.0,
  "alcanceKm": 50.0
}
```

Cadastre pedidos com prioridades distintas:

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
  "x": 15.0,
  "y": 0.0,
  "pesoKg": 9.0,
  "prioridade": "MEDIA"
}
```

Cadastre uma zona que torna necessário desviar a rota para `(10, 0)`:

```http
POST /zonas-exclusao
Content-Type: application/json

{
  "x": 5.0,
  "y": 0.0,
  "raioKm": 1.0
}
```

Crie as viagens e inicie os drones prontos:

```http
POST /planejamentos
```

```http
POST /simulacao/iniciar
```

Consulte o estado operacional e os indicadores:

```http
GET /drones/status
GET /relatorio/operacional
```

## Respostas de erro

Os erros seguem um formato consistente:

```json
{
  "status": 422,
  "codigo": "PEDIDO_INVIAVEL",
  "mensagem": "Nenhum drone cadastrado suporta o peso e o percurso completo.",
  "detalhes": []
}
```

| Status HTTP | Quando ocorre |
| --- | --- |
| `400 Bad Request` | Estrutura ou valores inválidos na requisição. |
| `404 Not Found` | Drone, viagem, planejamento ou zona não encontrado. |
| `409 Conflict` | Conflito operacional, como drone ocupado, sem fila ou bateria insuficiente. |
| `422 Unprocessable Entity` | Requisição válida, mas inviável para as regras do domínio, como pedido sem drone compatível ou destino em zona excluída. |

## Testes e build

Execute os comandos abaixo antes de enviar alterações.

### Backend

```powershell
Set-Location backend
mvn test
```

Os testes cobrem regras de domínio, planejamento, rotas seguras, API, estados da simulação, recarga e indicadores operacionais.

### Frontend

```powershell
Set-Location frontend
npm run test -- --run
npm run build
```

Opcionalmente, execute a verificação estática:

```powershell
npm run lint
```
