# Roteiro de apresentação — ChamadoTI

**Duração planejada:** 5 minutos, em sete slides. O destaque é a aplicação de Java e orientação a objetos. Abra `ChamadoTI_Apresentacao_Java.pdf` em tela cheia; os prints permitem apresentar mesmo sem executar o sistema.

## Slide 1 — O projeto · 0:00–0:25

“Meu projeto é o ChamadoTI, um sistema para gerenciar chamados de suporte técnico. O objetivo do trabalho foi aplicar Java em uma situação real: receber uma solicitação, organizar o atendimento e acompanhar a solução. A base é Java 21 com orientação a objetos e Spring Boot. Vou mostrar o resultado e dois exemplos do código que sustentam o funcionamento.”

## Slide 2 — O problema e a solução · 0:25–1:05

“Em um atendimento de suporte, precisamos saber qual é o problema, quem é o responsável e qual solicitação precisa de atenção primeiro. A aplicação reúne essas informações em uma fila. Há filtros, tabela e um quadro Kanban que organiza os chamados por estado. Solicitante, técnico e administrador têm permissões diferentes. O técnico acompanha o histórico, registra interações e resolve o chamado. Os prazos de resposta e resolução ajudam a identificar atrasos.”

**Aponte:** estados, prioridade, responsável e indicador de SLA no print. O Kanban apresenta a página atual da fila.

## Slide 3 — Organização em camadas · 1:05–1:45

“Organizei o código em camadas. A interface faz uma requisição HTTP; o controller recebe os dados; o service executa o caso de uso; e o repository acessa o banco. Essa organização ajuda a localizar responsabilidades. As regras de ciclo de vida e de SLA ficam em classes próprias. Uso interfaces e injeção pelo construtor para receber dependências. O sistema também possui uma interface de console que reutiliza os serviços Java.”

**Aponte:** o fluxo da esquerda para a direita. H2 é usado localmente; existe configuração de PostgreSQL para produção.

## Slide 4 — Record e validação · 1:45–2:30

“Este é um trecho real do DTO usado na abertura de chamado. Em Java, o record permite representar dados com componentes finais e gerar automaticamente métodos como os acessores, equals e hashCode. Assim, o contrato de entrada fica conciso. As anotações Jakarta Validation exigem conteúdo e limitam o tamanho dos campos. Os tipos de chamado, impacto e urgência são enums. O construtor compacto também estabelece os valores padrão quando esses dados não são informados.”

**Aponte:** `record Abertura`, `@NotBlank`, `@Size` e os tipos enum. Record é recurso da linguagem; as anotações de validação pertencem à biblioteca Jakarta Validation.

## Slide 5 — Enum, switch e exceção · 2:30–3:20

“Neste segundo trecho, a regra determina para quais estados um chamado pode avançar. A switch expression usa o estado atual para produzir um conjunto de destinos permitidos. Por exemplo, um chamado aberto pode ir para triagem ou ser cancelado. Já um chamado fechado não possui nova transição nesse fluxo. Se alguém tentar uma mudança inválida, a aplicação lança uma exceção de negócio. Essa regra fica centralizada e é reutilizada pelos serviços.”

**Aponte:** `switch`, `case`, `Set.of()` e `RegraNegocioException`. A classe também valida exigências como responsável e solução.

## Slide 6 — Datas e indicadores · 3:20–4:20

“Java também calcula os prazos e indicadores. Usei a API java.time, com LocalDateTime, Duration e um Clock injetado. Isso permite controlar o tempo nos testes. Ao consumir oitenta por cento do prazo, o SLA entra em risco; ao atingir o limite sem conclusão, fica violado. O backend calcula os tempos médios de resolução e primeiro atendimento e compartilha as definições entre endpoints e exportações. O dashboard apresenta os resultados com Chart.js. As metas futuras pendentes ficam fora do percentual global de cumprimento.”

**Aponte:** os indicadores e o exemplo com `Duration`. Se perguntarem: MTTR mede abertura até resolução; FRT mede abertura até primeiro início de atendimento no histórico.

## Slide 7 — Resultado e aprendizado · 4:20–5:00

“O principal resultado foi conectar os conceitos da linguagem em uma aplicação funcional: classes, interfaces, records, enums, exceções e manipulação de datas. Também trabalhei com API REST, persistência JPA, autenticação JWT e testes automatizados. O último build validado possui sessenta e quatro testes aprovados, incluindo regras de negócio, segurança e integração. O código e as instruções de execução estão no GitHub. O trabalho mostra como uma regra do domínio pode se transformar em comportamento verificável no sistema.”

**Finalize:** “Obrigado! Posso mostrar algum trecho ou responder às perguntas.”

## Preparação rápida

- Ensaie uma vez com cronômetro; preserve o foco nos dois trechos Java.
- Leve o PDF em um pendrive e mantenha uma cópia acessível pelo GitHub.
- O PDF já contém capturas reais do sistema; a apresentação funciona offline.
- Se houver tempo para demonstração, execute `./executar.ps1 -Perfil demo` com JDK 21 e faça login com a conta demonstrativa documentada no README principal.
- Os 64 testes são evidência do último build validado, não uma porcentagem de cobertura.

Repositório: https://github.com/ssousa230890/ChamadoTI
