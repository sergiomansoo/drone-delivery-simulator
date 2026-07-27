# Memórias de contexto utilizadas durante o desenvolvimento

## Contexto do projeto

- Projeto: **Drone Delivery Simulator**, desenvolvido para o teste prático de estágio da dti digital.
- Domínio: planejamento e simulação de entregas por drones em um plano bidimensional.
- Base operacional: ponto `(0, 0)`.
- Persistência: propositalmente em memória, adequada ao escopo local do desafio e reiniciada ao reiniciar o back-end.
- Linguagem da aplicação e da documentação: português do Brasil.

## Arquitetura definida

| Camada | Decisão |
| --- | --- |
| Back-end | Java 21, Spring Boot 3.5, Maven e Springdoc/Swagger |
| Front-end | React 19, Vite, React Router e Tailwind CSS |
| Comunicação | API REST em `http://localhost:8080` |
| Interface | Tema escuro com tons de azul; atualização periódica para acompanhar a simulação |
| Testes | JUnit/Spring Boot no back-end e Vitest/Testing Library no front-end |

## Entidades e responsabilidades principais

- **Drone:** possui capacidade máxima, alcance, bateria, estado e fila de viagens.
- **Pedido:** possui destino `(x, y)`, peso, prioridade, instante de chegada e status.
- **Viagem:** representa a rota planejada para um drone, seus pedidos, distância, status e estimativas de tempo.
- **Zona de exclusão:** área circular que não pode ser cruzada por uma rota.
- **Planejamento:** resultado da distribuição de pedidos viáveis entre drones aptos.

## Decisões de negócio persistentes

1. Um pedido pode usar coordenadas decimais; o plano 2D não é limitado a números inteiros.
2. Prioridade ordena a fila de pedidos pendentes: `ALTA`, depois `MEDIA`, depois `BAIXA`; pedidos da mesma prioridade respeitam a chegada.
3. O planejador considera capacidade, alcance, bateria e rota segura. Pedidos inviáveis não são associados a uma viagem e retornam erro apropriado.
4. Planejar não inicia automaticamente os drones. A execução pode ser lançada para uma viagem específica ou para todas as viagens prontas.
5. Uma viagem concluída atualiza o status dos pedidos e contribui para os indicadores de tempo médio e eficiência do drone.
6. O consumo de bateria considera a distância e a carga transportada; a simulação prevê a recarga posterior antes de liberar novamente o drone.
7. Os tempos exibidos representam uma simulação local baseada em timestamps e eventos, permitindo observar estados diferentes sem bloquear a API.
8. Caso uma linha reta atravesse uma zona de exclusão, o planejador calcula pontos de desvio para contornar a área proibida.

## Funcionalidades implementadas que orientaram o contexto

- Cadastro e consulta de drones, pedidos e zonas de exclusão.
- Planejamento de viagens e consulta de viagens.
- Simulação de lançamento individual e em lote, com estados, bateria e recarga.
- Fila de entregas por prioridade e ordem de chegada.
- Cálculo de tempo estimado de entrega e de ciclo completo.
- Indicadores operacionais: tempo médio por entrega e drone mais eficiente.
- Dashboard web para visualizar operação, pedidos, drones, viagens, zonas e indicadores.
- Documentação da API por Swagger e documentação de uso no README principal.

## Restrições técnicas lembradas durante as interações

- Não substituir o planejamento por uma simples operação CRUD: a simulação deveria evidenciar regras de negócio.
- Evitar alterações não solicitadas em arquivos já existentes ou não relacionados ao requisito em desenvolvimento.
- Não versionar `node_modules`, artefatos de build, tokens ou configurações locais.
- Executar testes de forma consolidada ao término de uma implementação, conforme preferência definida para este projeto.
