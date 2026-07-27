# Drone Delivery Simulator

Interface web e API para simular planejamento e operação de entregas por drones.

## Estrutura

- `backend/`: API Spring Boot com planejamento, bateria, estados de simulação, viagens, fila prioritária e zonas de exclusão aérea.
- `frontend/`: painel React para operar e acompanhar a simulação visualmente.

## Executar localmente

Pré-requisitos: Java 21, Maven, Node.js 20.19 ou superior e npm.

Em um terminal, inicie a API:

```powershell
Set-Location backend
mvn spring-boot:run
```

A documentação Swagger fica em `http://localhost:8080/swagger-ui/index.html`.

Em outro terminal, inicie a interface:

```powershell
Set-Location frontend
npm install
npm run dev
```

Abra `http://localhost:5173`. Por padrão, a interface consome `http://localhost:8080`; consulte `frontend/.env.example` para trocar a URL da API.
