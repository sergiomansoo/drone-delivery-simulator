# Regras adotadas para o uso de IA

## 1. Objetivo e responsabilidade

Estas regras orientaram o uso de IA como apoio ao desenvolvimento do **Drone Delivery Simulator**. A ferramenta foi utilizada para analisar requisitos, discutir alternativas, produzir código, criar documentação e apoiar testes. A autoria, as decisões finais e a validação do resultado permaneceram sob responsabilidade do desenvolvedor.

A IA não foi considerada fonte automática de verdade. Qualquer sugestão precisava ser confrontada com o enunciado, com as regras de negócio definidas para o simulador e com a execução real da aplicação.

## 2. Regra de aderência aos requisitos

1. O PDF do teste técnico da dti é a fonte principal para o escopo do sistema.
2. A implementação deve atender ao MVP antes de adicionar diferenciais. Os diferenciais não podem prejudicar o fluxo básico de cadastro, planejamento e entrega.
3. Quando um requisito estivesse aberto a mais de uma interpretação, a escolha deveria ser documentada e refletida de forma consistente no back-end, na API, na interface e no README.
4. Novas funcionalidades relevantes — especialmente as que mudam regras de negócio ou contratos HTTP — devem possuir uma especificação antes da implementação.
5. O projeto deve continuar executável localmente, sem depender de serviços pagos, bancos externos ou chaves privadas.

## 3. Regras de domínio e planejamento

1. A base de operações fica no ponto `(0, 0)` e os destinos são coordenadas de um plano bidimensional.
2. Coordenadas aceitam números decimais. Não há motivo de domínio para restringir uma malha 2D a valores inteiros.
3. Um drone só pode receber um conjunto de pedidos se a carga total respeitar sua capacidade máxima e se a rota segura estiver dentro de seu alcance.
4. O planejamento deve tentar reduzir viagens desnecessárias, agrupando pedidos compatíveis quando a capacidade, a autonomia e a rota permitirem.
5. Pedidos pendentes são ordenados por prioridade (`ALTA`, `MEDIA`, `BAIXA`) e, em caso de empate, pela ordem de chegada.
6. Um pedido que nenhum drone consegue atender não deve permanecer como se estivesse planejado: a API deve informar a inviabilidade com uma resposta adequada.
7. A viagem é uma entidade de domínio própria. Ela registra o drone responsável, os pedidos, a rota, a distância, os tempos estimados e seu status.

## 4. Regras de simulação

1. Planejar e executar são operações distintas: o planejamento apenas cria viagens; o lançamento é uma ação explícita posterior.
2. A execução pode começar para uma viagem específica ou para todas as viagens prontas, permitindo demonstrar cenários diferentes na interface.
3. O ciclo do drone deve seguir os estados `IDLE → CARREGANDO → EM_VOO → ENTREGANDO → RETORNANDO → IDLE`.
4. As transições não devem ocorrer todas em uma única chamada de API. O objetivo é que o usuário possa observar estados intermediários durante a simulação.
5. A passagem do tempo deve ser modelada com eventos e timestamps, evitando `Thread.sleep` ou operações que bloqueiem requisições HTTP.
6. Antes do lançamento, deve haver bateria suficiente para a rota planejada. O consumo considera a distância e a carga transportada.
7. Após concluir a entrega e retornar à base, o drone deve passar pelo período de recarga antes de ficar novamente disponível.
8. A conclusão da viagem deve atualizar os pedidos associados para `ENTREGUE`, armazenar a duração observada e alimentar os indicadores operacionais.

## 5. Regras de rotas e zonas de exclusão

1. Uma zona de exclusão aérea é uma área circular proibida ao voo, definida por centro e raio.
2. A rota direta não pode atravessar ou tocar uma zona cadastrada.
3. Se a rota direta estiver bloqueada, o planejador deve calcular um desvio seguro por pontos intermediários, mantendo uma margem em relação à zona.
4. Se não for possível gerar uma rota segura e viável dentro do alcance do drone, a viagem não pode ser planejada silenciosamente como válida.
5. A distância usada para alcance, tempo e bateria deve ser a distância da rota segura efetivamente planejada, e não apenas a distância em linha reta.

## 6. Regras de arquitetura e implementação

1. O back-end deve permanecer em Java 21 com Spring Boot, mantendo separação entre controller, service, domínio, repositório em memória, algoritmo de rota e componentes de simulação.
2. A API deve seguir convenções REST, usar DTOs para entrada e saída e permanecer documentada pelo Swagger/OpenAPI.
3. O front-end deve ser independente do back-end: React, Vite e Tailwind CSS consomem os endpoints públicos, sem acesso direto às estruturas internas do servidor.
4. A interface deve usar tema escuro e tons de azul, priorizar leitura operacional e atualizar os dados periodicamente enquanto houver simulações em andamento.
5. Alterações devem manter compatibilidade com as funcionalidades já entregues, evitando regressões em endpoints, regras de planejamento e telas existentes.
6. Quando a concorrência puder existir no ciclo de eventos, estruturas seguras devem ser mantidas para proteger os dados em memória, mesmo que o avaliador execute a aplicação individualmente.

## 7. Regras de contratos HTTP e validação

1. Toda entrada recebida pela API deve ser validada no servidor; a interface é uma camada adicional de conveniência, não a única proteção.
2. `400 Bad Request` deve indicar dados ausentes ou inválidos, como peso não positivo ou campos fora do formato esperado.
3. `404 Not Found` deve indicar que o recurso solicitado não existe.
4. `409 Conflict` deve indicar que a operação não é válida no estado atual, como tentar iniciar uma viagem que não está pronta.
5. `422 Unprocessable Entity` deve indicar que o pedido é válido sintaticamente, mas inviável segundo as regras de negócio — por exemplo, capacidade ou autonomia insuficiente.
6. Respostas de erro devem trazer uma mensagem compreensível para a interface e para quem testa a API pelo Swagger.

## 8. Regras de qualidade e validação

1. Testar as regras principais com testes automatizados de unidade e integração no back-end e testes de componentes, utilitários e páginas relevantes no front-end.
2. Conforme a estratégia definida durante o desenvolvimento, executar a bateria de testes ao fim de cada implementação completa, corrigindo os problemas encontrados antes da entrega.
3. Complementar testes automatizados com validações manuais: cadastro de drones e pedidos, planejamento, lançamento individual e em lote, transições de estado, bateria, recarga, zonas, fila e indicadores.
4. Antes de declarar uma funcionalidade concluída, verificar o resultado no endpoint ou tela correspondente e registrar qualquer limitação identificada.
5. Manter README, Swagger e contratos de resposta alinhados ao código que está versionado.

## 9. Regras de versionamento e segurança

1. Usar commits em inglês e com objetivo claro, evitando misturar uma funcionalidade com mudanças não relacionadas.
2. Não versionar segredos, tokens, credenciais, arquivos locais de ambiente, diretórios de dependências ou artefatos de build.
3. Versionar arquivos de exemplo, como `.env.example`, quando eles forem necessários para orientar a execução local.
4. Não remover, reescrever ou enviar arquivos fora do escopo da solicitação sem confirmar o impacto da mudança.

## 10. Regra de transparência no uso de IA

Este documento registra o processo de forma intencionalmente transparente. A IA foi uma ferramenta de apoio de engenharia: ajudou a acelerar análise, implementação e revisão, mas não substituiu a interpretação do enunciado nem a validação humana do resultado entregue.
