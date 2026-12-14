# Roteiro de apresentação — ChamadoTI

**Duração aproximada:** 5 minutos, em sete slides. As falas abaixo usam uma linguagem simples e mantêm o foco em Java. As orientações em negrito são apenas para você; não precisam ser lidas em voz alta.

## Slide 1 — O projeto · 0:00–0:25

“Meu projeto é o ChamadoTI, um sistema para organizar pedidos de suporte técnico. Um chamado é um pedido de ajuda, como quando um computador para de funcionar. O objetivo foi usar Java para resolver esse tipo de problema. Vou mostrar algumas telas e dois exemplos do código.”

**Na tela:** apresente o nome do projeto e a imagem do sistema.

## Slide 2 — O problema e a solução · 0:25–1:05

“Quando chegam vários pedidos de ajuda, fica difícil saber qual atender primeiro e quem está cuidando de cada um. O sistema reúne esses pedidos em uma fila. Cada chamado tem uma prioridade, uma situação e um responsável. Neste quadro, chamado Kanban, os pedidos ficam separados por etapas do atendimento. Assim, a equipe consegue acompanhar o trabalho. Também é possível pesquisar chamados, registrar comentários e consultar o que já aconteceu em cada atendimento.”

**Na tela:** aponte as colunas do quadro e um chamado. Explique que cada coluna representa uma etapa.

## Slide 3 — Como o código foi organizado · 1:05–1:45

“Para organizar o código Java, dividi o sistema em partes, cada uma com uma tarefa. Uma parte recebe o pedido feito na tela. Outra verifica as regras, por exemplo, se uma mudança de situação é permitida. E outra salva ou consulta os dados no banco. Essa separação facilita encontrar e corrigir problemas. É uma aplicação da orientação a objetos: dividir as responsabilidades entre classes, em vez de colocar tudo em um único lugar.”

**Na tela:** acompanhe as setas da esquerda para a direita. Não é necessário ler todos os nomes em inglês.

## Slide 4 — Java ajudando a organizar os dados · 1:45–2:30

“Este primeiro exemplo mostra os dados necessários para abrir um chamado, como título e descrição. Usei um recurso do Java chamado record, que reúne essas informações e evita escrever várias linhas repetidas de código. Aqui também existem validações. Por exemplo, esta marcação impede que o título fique vazio, e esta outra limita o tamanho do texto. Isso ajuda a evitar pedidos incompletos e mostra que o sistema confere as informações antes de continuar.”

**Na tela:** aponte `record Abertura`, `@NotBlank` e `@Size`. O record é um recurso do Java; as marcações de validação vêm de uma biblioteca usada no projeto.

## Slide 5 — Java controlando as regras · 2:30–3:20

“Neste segundo exemplo, o Java controla as mudanças de situação do chamado. O enum define uma lista de opções permitidas, como aberto, em atendimento e resolvido. Já o switch verifica a situação atual e determina quais mudanças podem acontecer. Por exemplo, um chamado aberto pode seguir para a triagem, que é a avaliação inicial do pedido. Se alguém tentar uma mudança que não é permitida, o sistema bloqueia a operação. Assim, a regra fica no código e vale para todos que usam o sistema.”

**Na tela:** aponte `switch`, um `case` e `RegraNegocioException`. Explique a exceção como o aviso usado pelo código para interromper uma ação inválida.

## Slide 6 — Prazos e gráficos · 3:20–4:20

“O sistema também acompanha o prazo de atendimento. Esse prazo é chamado de SLA. O Java faz os cálculos usando as datas do chamado. Quando oitenta por cento do prazo já passou, aparece um alerta. Por exemplo, se o prazo fosse de dez horas, o alerta apareceria depois de oito horas. Se o limite for atingido sem concluir aquela etapa, o sistema indica atraso. Os gráficos ajudam a enxergar o resultado: quantos chamados existem, quantos foram resolvidos e quanto tempo a equipe leva para atender. O Java calcula os números, e a biblioteca de gráficos mostra essas informações na tela.”

**Na tela:** mostre os indicadores e um gráfico. Não é necessário explicar a fórmula linha por linha.

## Slide 7 — Resultado e aprendizado · 4:20–5:00

“O principal aprendizado foi usar os conceitos de Java em um sistema que funciona na prática. Trabalhei com classes para dividir as tarefas, records para reunir dados, enums para definir opções e exceções para tratar situações inválidas. O projeto também tem login, banco de dados e testes automáticos. Na última execução completa registrada, os sessenta e quatro testes passaram. O código e as instruções estão no GitHub. Obrigado! Fico à disposição para as perguntas.”

**Na tela:** destaque Java e o endereço do repositório.

## Se o professor perguntar

- **Por que Java?** Porque permite organizar as regras em classes e oferece recursos para trabalhar com dados, datas e tratamento de erros.
- **O que é Spring Boot?** É uma ferramenta que facilita criar e executar a aplicação web em Java.
- **O que é banco de dados?** É onde o sistema guarda informações, como usuários e chamados.
- **O que os testes fazem?** Conferem automaticamente se determinados comportamentos do sistema funcionam como esperado.
- **O que é SLA?** É o prazo definido para responder ou resolver um chamado.

## Preparação rápida

- Abra `ChamadoTI_Apresentacao_Java.pdf` em tela cheia. Ele já contém imagens reais das telas e do código, então pode ser apresentado sem abrir o sistema.
- Ensaie com um cronômetro. Faça pequenas pausas para apontar as imagens e explicar os dois trechos de Java.
- Use as falas como apoio; não precisa decorar palavra por palavra.
- Leve o PDF em um pendrive e mantenha outra cópia acessível pelo GitHub.
- Os 64 testes se referem à última execução completa registrada, não à porcentagem de código testado.

Repositório: https://github.com/ssousa230890/ChamadoTI
