# ChamadoTI — Relatório Técnico Executivo e Arquitetural

**Data:** 10/12/2026. **Versão declarada:** 1.0.0. **Escopo:** código-fonte, configuração, migrations, interface, scripts operacionais e testes presentes no repositório.

> **Evolução posterior à auditoria:** as divergências entre `DashboardService` e `IndicadoresService` descritas neste diagnóstico foram tratadas. `MetricasAtendimento` centraliza as regras; endpoints legados delegam à fonte única e estão depreciados no OpenAPI. Gráfico e CSV usam metas de resposta + resolução e excluem pendentes do percentual. O contrato atualizado e as evidências de 54 testes Java e duas regressões de navegador estão no README. As seções seguintes preservam o retrato da auditoria original.

> **Autenticação otimizada posteriormente:** conversão JWT, validação de identidade e verificações de ID/perfil usam `UsuarioAutenticacaoView`, sem foto ou hash de senha. A suíte passou a 58 testes, incluindo inspeção SQL que comprova a seleção de apenas cinco campos na autenticação Bearer. Consultas de negócio à entidade completa continuam separadas desse fluxo.

> **Demonstração renovável posteriormente:** implementado `POST /api/admin/demo/renovar-cenarios`, exclusivo de administradores com `demo` ativo (`showcase` é alias), ausente com `prod`. A V7 aditiva registra a procedência dos seeds sem alterar V1–V6; a renovação desloca datas e histórico pelo `Clock`, preservando registros manuais/editados e durações. A suíte passou a 64 testes aprovados. Uso e limites estão no README.

Esta auditoria documental distingue implementação de comprovação operacional. Foram inspecionados arquivos reais; não foram alterados código, banco ou servidor. Os resultados de testes citados vêm dos relatórios existentes em `target/surefire-reports`, sem nova execução nesta auditoria. Não houve teste de carga, pentest, medição de cobertura ou certificação WCAG. Versões transitivas foram conferidas nos artefatos locais de `target/dependency` e no classpath dos relatórios de testes; esses diretórios representam o build disponível, enquanto o `pom.xml` declara as versões diretas.

## 1. Visão Geral e Arquitetura do Sistema

### 1.1 Arquitetura identificada

O ChamadoTI é um **monolito em camadas**, com organização por responsabilidades e elementos de DDD leve. O mesmo processo Spring Boot serve uma API REST e arquivos estáticos. O navegador consome JSON por Fetch API e monta a interface com JavaScript puro. Não há Thymeleaf, JSP ou aplicação frontend separada no build.

O fluxo predominante é `Controller REST → Service transacional → JpaRepository / EntityManager → banco`. A interface de console reutiliza serviços do mesmo contexto Spring, iniciando com `--console` e sem servidor web. A entrada canônica é `src/main/java/br/com/chamadoti/Main.java`.

A separação do domínio é parcial: `CicloVidaChamado` e `CalculadoraSla` concentram regras independentes, mas serviços de aplicação importam entidades JPA, repositórios concretos e `Hibernate.unproxy`. O record de domínio `Chamado` e a porta `ChamadoRepository` coexistem com `ChamadoEntity`, usados especialmente na compatibilidade/importação legada. Portanto, não se caracteriza uma arquitetura hexagonal integral nem modularidade imposta por módulos de build.

### 1.2 Organização do código

| Área | Localização e responsabilidade |
|---|---|
| Inicialização/configuração | `br.com.chamadoti.Main`, `config`: aplicação, segurança, JWT, OpenAPI, relógio, bootstrap e importação |
| Domínio | `domain.chamado`, `domain.sla`, `domain.usuario`, `domain.exception`, `domain.repository`: estados, prioridades, transições, SLA e contratos |
| Aplicação | `application.dto`, `application.service`: records de entrada/saída, autorização e casos de uso |
| Persistência | `infrastructure.persistence`: entidades, repositories, mapper, Specifications e adaptador legado |
| Segurança e migração | `infrastructure.security`, `infrastructure.migration`: identidade, conversão JWT e importação TSV |
| Interfaces | `interfaces.web` e `interfaces.console`: controllers REST, tratamento de erros e menu de terminal |
| Migrations | `resources/db/migration`, `db/demo`, `db/prod`; migrations Java em `src/main/java/db/showcase` |
| Frontend | `resources/static/index.html`, `app.js`, `itsm.js`, `style.css`; módulos e CSS em `static/ui` |
| Bibliotecas estáticas | `static/vendor/chart.umd.js` e licença do Chart.js |
| Validação/operação | `src/test/java`, `test/web`, `test/postgres`, `ops`, `executar.ps1`, `docker-compose.yml` |

`target`, `out` e `dist` são artefatos de compilação/distribuição; sua presença não comprova que todas as cópias empacotadas correspondam ao fonte atual.

### 1.3 Modelo de domínio e persistência

| Entidade | Dados e relacionamentos identificados |
|---|---|
| `UsuarioEntity` | Nome, e-mail único, senha BCrypt, perfil, especialidade, foto, ativo, versão de autenticação e versão JPA |
| `ChamadoEntity` | Protocolo único, título, descrição, tipo, impacto, urgência, prioridade, estado, solução e datas; referências a solicitante, técnico e categoria; artigo de solução opcional |
| `CategoriaEntity` | Nome único, descrição e ativação |
| `RegraSlaEntity` | Categoria + prioridade com metas de primeira resposta e resolução em minutos |
| `ArtigoEntity` | Categoria, autor, título, conteúdo, publicação e atualização |
| `HistoricoEntity` | Chamado, autor, evento, visibilidade, conteúdo, valores anterior/novo e instante |

Chamado usa `@ManyToOne(LAZY)` para usuários e categoria. Outros vínculos são IDs escalares no Java, com chaves estrangeiras no SQL. As migrations também criam controle de importação legada e `sequencia_protocolo`; a abertura atual utiliza `chamado_id_seq` com `nextval`, e não essa tabela de sequência por ano/tipo.

Enums existentes:

- **Status:** `ABERTO`, `EM_TRIAGEM`, `EM_ATENDIMENTO`, `AGUARDANDO_USUARIO`, `RESOLVIDO`, `FECHADO`, `CANCELADO`.
- **Prioridade:** `BAIXA`, `MEDIA`, `ALTA`, `CRITICA`.
- **Perfil:** `SOLICITANTE`, `TECNICO`, `ADMIN`.
- **Tipo:** `INCIDENTE`, `REQUISICAO_SERVICO`, `DUVIDA`, com protocolos `INC`, `REQ` e `DUV`, ano e número.
- **Impacto:** baixo/médio/alto; **urgência:** baixa/média/alta; **SLA:** no prazo, próximo de vencer ou violado.

O banco possui constraints para integridade referencial, valores permitidos, unicidade, metas positivas e exigência de solução/técnico em estados específicos. Entidades mutáveis de cadastro e chamado possuem `@Version`.

## 2. Inventário de Funcionalidades Implementadas

### 2.1 Autenticação, autorização e perfis

`AuthController`, `AuthService`, `JwtConfig`, `SecurityConfig`, `TokenConverter` e `IdentidadeAtual` implementam:

- Login por e-mail/senha com usuário ativo e BCrypt custo 12; resposta de erro genérica.
- JWT HS256 com validade de **900 segundos (15 minutos)**, emissor e audiência `chamadoti`, identificador e versão de autenticação.
- API sem sessão HTTP de autenticação, com Bearer no cabeçalho. O frontend guarda o token em memória; a preferência de tema usa localStorage.
- Consulta ao banco para validar usuário, perfil atual e versão do token. Logout, troca de senha e alterações administrativas invalidam tokens por incremento dessa versão. O logout revoga os tokens do usuário, abrangendo outros dispositivos.
- Solicitante restrito aos próprios chamados; técnico e administrador operam a fila geral. A política não limita técnicos apenas aos chamados atribuídos a eles.
- Administração de usuários, ativação, perfil, especialidade e redefinição de senha; proteção contra remoção do último administrador e contra autodesativação administrativa.
- Em produção, bootstrap de administrador por variáveis de ambiente quando não existe administrador ativo. Segredo JWT obrigatório em produção; geração/persistência de chave local no modo padrão.

Há autorização nos serviços com `@PreAuthorize`, além da proteção HTTP. CSRF está desativado para o modelo Bearer sem cookies de autenticação. CSP e política de referência estão configuradas. Não foram identificados refresh token, recuperação autônoma de senha, MFA, SSO ou limitação de tentativas no login HTTP. O console possui limite próprio de três tentativas.

### 2.2 Ciclo de vida dos chamados

`ChamadoController`, `ChamadoService` e `CicloVidaChamado` disponibilizam abertura, consulta, triagem, atribuição, espera, retomada, resolução, fechamento, cancelamento, reclassificação de prioridade, comentários e histórico.

| Estado de origem | Transições previstas |
|---|---|
| Aberto | Em triagem; cancelado |
| Em triagem | Em atendimento mediante atribuição; cancelado |
| Em atendimento | Aguardando usuário; resolvido; cancelado |
| Aguardando usuário | Em atendimento; cancelado |
| Resolvido | Fechado |
| Fechado / cancelado | Sem transições de saída |

A abertura identifica o solicitante pela autenticação, valida conteúdo e categoria ativa, calcula prioridade por impacto/urgência e grava protocolo, metas e histórico. A equipe pode informar prioridade explícita. A atribuição ocorre em triagem: técnico assume para si; administrador pode escolher responsável ativo autorizado.

A resolução exige solução e permite **vincular artigo publicado da mesma categoria**. O fechamento é confirmado pelo solicitante proprietário ou administrador. Não há reabertura de estado terminal nem fluxo dedicado de transferência de atendimento já iniciado.

Comentários podem ser públicos ou internos; notas internas e sua leitura ficam restritas à equipe. Uma resposta pública do solicitante em espera retoma o atendimento. A primeira manifestação pública da equipe registra primeira resposta; nota interna não a substitui. Histórico paginado registra abertura, atribuição, status, prioridade e interações, incluindo autor e valores anteriores/novos conforme o evento.

As alterações de chamado usam bloqueio pessimista e versionamento JPA. Não foram localizados upload/download ou entidade de **anexos de chamados**. A foto do técnico é uma funcionalidade distinta.

### 2.3 Prazos e SLA

`CatalogoService`, `ChamadoService` e `CalculadoraSla` implementam regras por categoria/prioridade, com metas de primeira resposta pública e resolução. Na criação de categoria, são geradas quatro regras iniciais; administrador pode ajustá-las.

Os prazos são calculados em **minutos corridos desde a abertura**, sem calendário útil, feriados ou pausa durante espera pelo usuário. O alerta começa em **80% do intervalo da meta**; sem conclusão, o prazo atingido é violação. Conclusão exatamente no limite permanece no prazo. Cancelamento torna o SLA não aplicável no DTO operacional e é excluído das avaliações analíticas.

Reclassificar prioridade exige justificativa e recalcula metas a partir da abertura original. Alterar a configuração do catálogo não constitui recálculo automático de todos os chamados existentes.

Os alertas existentes são indicadores calculados nas consultas e exibidos na interface. Não foram identificados agendador de escalonamento, notificações por e-mail ou push em tempo real.

### 2.4 Fila e operação

`ChamadoSpecifications`, `app.js`, `itsm.js` e `ui/workspace.js` oferecem:

- Busca por protocolo, título, descrição e nome do solicitante; filtros por status, prioridade, categoria e técnico.
- Paginação no servidor, com tamanho limitado a 100; interface de chamados solicita 20 registros. Ordenação atual fixa por ID decrescente.
- Quatro cards de contagem clicáveis, com `aria-pressed`, sincronizados ao seletor de status. Novo clique no card selecionado limpa esse filtro. Os contadores usam consultas próprias por status, sem reproduzir todos os filtros da lista.
- Tabela e Kanban com sete estados, detalhes em modal, badges, responsável, SLA e ações conforme perfil/estado.
- **Kanban restrito à página atual**, com indicação textual dessa limitação. Não há arrastar e soltar persistindo status.
- Busca global por `Ctrl+K`/`Cmd+K`, com chamados autorizados e artigos publicados, limitada a 12 resultados.
- Estados de carregamento, vazio e erro, notificações, navegação responsiva e temas claro/escuro por tokens CSS.

### 2.5 Dashboard, gráficos e relatórios

O dashboard atual consulta `/api/indicadores`, protegido para administrador, por `IndicadoresService`. Há filtros temporais predefinidos e personalizados, categoria e técnico, comparação com intervalo anterior e metodologia enviada no próprio retorno.

| Indicador | Definição implementada |
|---|---|
| Volume, estados e prioridades | Chamados abertos no intervalo; status é o estado atual, não fotografia histórica |
| Fila aberta | Estados não encerrados, incluindo triagem, atendimento e espera |
| Críticos gerenciais | Prioridades alta e crítica ainda ativas |
| SLA global | Metas de resposta/resolução concluídas ou já vencidas; metas futuras pendentes ficam fora do denominador |
| Violações e proximidade | Chamados ativos contados uma vez, considerando as duas metas |
| MTTR | Média abertura → resolução para resoluções no intervalo, inclusive de chamados abertos antes |
| FRT | Abertura → primeiro início de atendimento registrado no histórico, diferente da primeira resposta pública do SLA |
| Ranking | Resolvidos, carga atual em atendimento, MTTR e cumprimento da resolução por técnico |
| Séries | Evolução diária até 30 dias e mensal até 12 meses, respeitando o intervalo selecionado |

Ausência de amostra retorna `null` nos indicadores aplicáveis. SLA comparado varia em pontos percentuais. A carga do ranking considera atendimento atual; não é uma fotografia histórica.

`ui/charts.js` renderiza quatro gráficos Chart.js: evolução em linhas/área, rosca de status com total central, barras horizontais por categoria e barras agrupadas de SLA por prioridade. O gráfico de SLA inclui pendentes futuros na distribuição; esse denominador difere intencionalmente do KPI global.

Há CDN versionada com SRI, fallback local, verificação da biblioteca, destruição de instâncias ao substituir dados, atualização de tema com `update('none')`, skeleton, estados vazios/erro e tabelas alternativas. Clique em status/categoria abre a fila filtrada; a fila representa estados atuais, não necessariamente o mesmo recorte analítico.

Também permanecem `/api/dashboard` e `/api/dashboard/executivo`, calculados por `DashboardService`, com contrato e denominadores diferentes dos indicadores atuais. Por exemplo, o resumo anterior considera crítica apenas a prioridade CRITICA e calcula cumprimento sobre metas concluídas.

Exportações existentes:

- **Fila:** CSV UTF-8 com BOM, filtros e escopo de acesso, até 10.000 chamados; rejeita exportação maior e neutraliza início de fórmulas de planilha.
- **Dashboard:** CSV montado no navegador a partir do painel carregado.
- **API:** especificação OpenAPI e Swagger UI. Documentação de API não equivale a relatório de negócio.

### 2.6 Conhecimento, cadastros e operação auxiliar

`ConhecimentoService` oferece pesquisa paginada, criação, edição, publicação/despublicação e exclusão de artigos. Solicitantes só consultam publicados; equipe gerencia conteúdo. Artigo vinculado a chamado não pode ser excluído. Sugestões por categoria e termos são determinísticas, limitadas a três artigos, sem IA externa.

Há catálogo administrativo de categorias e SLAs, mas não catálogo completo de ofertas com formulários específicos e aprovações.

Fotos de técnicos são recebidas como data URL JPG/PNG, limitadas a 1 MB, com validação real do formato, dimensões máximas e 8 megapixels. O servidor recorta/redimensiona para JPEG 256×256, remove metadados pela recodificação e grava Base64 em `usuario.foto`. O formulário permite pré-visualização e a interface usa fotos/avatares.

A importação TSV legada é explícita, desativada por padrão, transacional e controlada por origem/checksum. Existem seeds demonstrativos separados da produção: V4 adiciona 15 cenários, incluindo dois críticos próximos do vencimento e um violado na criação; V5 adiciona equipe e histórico para indicadores. Como são migrations executadas uma vez, seus horários **não são renovados a cada apresentação**.

Existem scripts de execução, backup H2/PostgreSQL e homologação PostgreSQL, Docker Compose para PostgreSQL 16 Alpine e geração de distribuição ZIP com runtime `jlink`. Não foi identificado instalador MSI/EXE via `jpackage`. `/health` verifica estado de prontidão Spring, sem consulta explícita ao banco.

## 3. Matriz de Tecnologias por Tarefa / Camada

| Camada/tarefa | Tecnologia e versão verificada | Emprego/evidência |
|---|---|---|
| Linguagem/runtime | Java 21; biblioteca padrão | `pom.xml`, records, switch expressions, tempo, NIO, Scanner, ImageIO/AWT |
| Aplicação | Spring Boot **3.5.16** | Parent Maven e starters; bootstrap e configuração |
| HTTP/MVC | Spring Framework/Web MVC **6.2.19**; Tomcat **10.1.55** | REST, arquivos estáticos e servidor embutido; artefatos runtime |
| Segurança | Spring Security **6.5.11** | Method Security, BCrypt, Resource Server JWT |
| JWT | Nimbus JOSE JWT **9.37.4** | HS256 por APIs Spring OAuth2 JOSE |
| Persistência | Spring Data JPA **3.5.13**; Hibernate ORM **6.6.53.Final**; Jakarta Persistence **3.1.0** | Repositories, Specifications, entidades, locks e JPQL |
| Conexões | HikariCP **6.3.3** | Pool configurado com máximo de cinco conexões |
| Banco local | H2 **2.3.232** | Banco em arquivo e testes em modo PostgreSQL |
| Banco produção | Driver PostgreSQL **42.7.11**; imagem `postgres:16-alpine` | Perfil prod e Compose; patch do servidor não fixado pela tag |
| Migrations | Flyway **11.7.2** | SQL, migrations Java e módulo PostgreSQL |
| Validação | Jakarta Validation **3.0.2**; Hibernate Validator **8.0.3.Final** | DTOs e parâmetros validados |
| JSON | Jackson core/databind **2.21.4** | Serialização REST; rejeição de campos desconhecidos |
| Documentação | Springdoc **2.10.1**; Swagger UI **5.35.1** | `/v3/api-docs`, `/swagger-ui`; Springdoc explícito no POM |
| Frontend | HTML5, CSS e ECMAScript/Vanilla JS sem versão de framework | `static/index.html`, scripts clássicos e módulos ES; sem Tailwind/Bootstrap/React/Thymeleaf |
| Temas e gráficos | Tokens CSS próprios; Chart.js **4.4.8** | `ui/theme.js`, `tokens.css`, `chart-theme.js`, CDN e vendor local |
| Logs | SLF4J **2.0.18**; Logback **1.5.34** | Logging do Boot; erros tratados sem conteúdo sensível |
| Build/distribuição | Maven local **3.9.11**, plugins Boot/Surefire/dependency, JDK jlink | `.tools`, `pom.xml`, `executar.ps1`; versão dos plugins herdada quando não declarada |
| Testes Java | JUnit Jupiter **5.12.2**, Mockito **5.17.0**, Spring Test **6.2.19**, Security Test **6.5.11** | Dependências resolvidas nos XML Surefire; MockMvc e testes de domínio/integração |
| Testes de navegador | Playwright, declaração **^1.65.2**, Node.js/CommonJS | `.tools/browser/package.json`, scripts `test/web/*.cjs`; declaração com intervalo, não pinagem exata |
| Operação | PowerShell, shell, Docker Compose, `pg_dump` | `ops`, Compose e empacotamento; sem pipeline CI identificado |

Micrometer Observation aparece transitivamente, mas não há starter Actuator nem endpoints de métricas operacionais configurados. Tomcat trazer um artefato WebSocket também não significa que o sistema implemente notificações WebSocket.

## 4. Diagnóstico Técnico — Pontos Fortes e Dívidas Técnicas

### 4.1 Pontos fortes

1. **Regras explícitas:** transições e cálculo de SLA isolados, validações em DTOs/serviços e constraints complementares no banco.
2. **Autorização efetiva no backend:** escopo do solicitante nas consultas, serviços protegidos, segregação de notas internas e revogação por versão de autenticação.
3. **Persistência controlada:** Flyway, `ddl-auto=validate`, Open Session in View desativado, transações, locks e `@Version`. A listagem de chamados usa EntityGraph para solicitante/técnico/categoria, reduzindo risco de N+1 nessa rota.
4. **Erros padronizados:** `TratamentoErros` já fornece ProblemDetail para validação, negócio, acesso, ausência de recurso e conflitos, com respostas genéricas para falhas inesperadas.
5. **Segurança da interface e dos arquivos:** conteúdo dinâmico montado com APIs DOM/textContent, CSP, fallback de gráficos com integridade CDN, saneamento de CSV e recodificação de imagens.
6. **UX operacional:** filtros paginados, cards acessíveis, estados de carregamento/erro/vazio, temas, redução de movimento e tabelas equivalentes aos gráficos. Isso é evidência de cuidados de acessibilidade, sem comprovar conformidade WCAG completa.
7. **Separação de ambientes:** produção PostgreSQL sem seed demonstrativo, bootstrap por ambiente e console H2 desativado.
8. **Testes existentes:** 12 classes nos relatórios Surefire somam **48 testes, zero falhas, zero erros e zero ignorados**. Cobrem segurança, domínio, migrations, importação, chamados, conhecimento/ITSM, indicadores, fotos e OpenAPI. Há scripts Playwright e homologação PostgreSQL adicionais fora do ciclo Maven.

### 4.2 Achados e limites

Os riscos de escala abaixo decorrem da leitura das consultas e estruturas; não foram medidos sob carga. Não foi feita análise de CVEs, portanto nenhuma vulnerabilidade é atribuída somente pela versão de uma dependência.

| Prioridade | Evidência concreta | Impacto e encaminhamento |
|---|---|---|
| Alta | `IndicadoresService` percorre projeções de todos os chamados anteriores ao fim solicitado, com subconsulta de primeiro atendimento; não há cache | Custo cresce com histórico, mesmo para janela curta. Medir planos/latência no PostgreSQL; restringir conjuntos por eventos relevantes e avaliar pré-agregação/cache curto |
| Alta | `DashboardService` e `IndicadoresService` mantêm fórmulas distintas; FRT atual difere de primeira resposta pública | Consumidores podem comparar métricas incompatíveis. Versionar contratos e centralizar definições sem alterar silenciosamente resultados |
| Alta | Login HTTP sem controle de frequência; Swagger público; configuração padrão local sem TLS | Antes de acesso externo, definir proteção contra abuso, HTTPS/proxy, exposição da documentação e gestão de segredos. Loopback padrão reduz exposição; não substitui desenho de produção |
| Média | `HistoricoEntity.autor` é LAZY e `HistoricoJpaRepository` não tem EntityGraph correspondente | A montagem do histórico pode produzir consultas adicionais por autor. Confirmar com contagem SQL e usar projeção/EntityGraph preservando paginação |
| Média | Segurança consulta usuário no conversor JWT e na identidade; foto é coluna comum de `UsuarioEntity` | Autenticação pode buscar dados grandes e repetir acessos. Usar projeção de segurança e separar foto da leitura de identidade |
| Média | `RelatorioService` carrega até 10.000 entidades e monta StringBuilder/byte[] | Exportação consome memória proporcional ao lote, embora limitada. Adotar projeção e streaming se o limite crescer |
| Média | `ChamadoService` concentra ciclo, autorização, mapeamento, histórico e acesso JPA; entidades têm campos públicos | Aumento de acoplamento e dificuldade de evolução. Extrair políticas/coordenadores gradualmente e encapsular mutações relevantes |
| Média | Existem locks e `@Version`, mas comandos não exigem versão enviada pelo cliente | Serialização não impede intenção do usuário baseada em tela antiga. Avaliar versão no DTO de comando ou ETag/If-Match com conflito explícito |
| Média | `/health` usa apenas ApplicationAvailability; não há Actuator | Prontidão pode continuar UP com banco indisponível. Acrescentar health de dependências e métricas sem expor detalhes ao público |
| Média | Handler gera identificador de falha, mas não o devolve ao cliente; logging inesperado é bastante reduzido | Suporte tem dificuldade de correlacionar erro. Retornar ID de correlação e registrar diagnóstico estruturado com redação de dados sensíveis |
| Média | Testes browser/PostgreSQL dependem de scripts; não há CI, JaCoCo ou Testcontainers configurados | Resultados locais não garantem repetibilidade contínua. Automatizar suites e medir cobertura de regras críticas, sem presumir percentual atual |
| Média | Kanban agrupa somente os 20 itens carregados; contadores de cards têm escopo diferente dos filtros | Pode parecer visão integral da fila. Reforçar rótulos e criar carregamento/paginação por coluna quando necessário |
| Média | Seeds usam datas relativas na execução única das migrations | SLAs de apresentação envelhecem. Criar reset/reseed exclusivo de ambiente demo, separado de migrations imutáveis |
| Baixa | Buscas usam `lower(...) LIKE '%termo%'`; há índices convencionais, mas não busca textual especializada | Possíveis varreduras em volume elevado. Medir antes de introduzir trigramas/full-text PostgreSQL |
| Baixa | Parte dos serviços usa Clock injetado, mas autenticação e cadastros também usam relógio direto | Testes temporais e padronização de fuso ficam menos consistentes. Uniformizar Clock e política de timestamps |

O histórico atual é de eventos do chamado, não trilha completa e imutável de todo cadastro/administração. Autor é relacionado ao usuário atual; não há snapshot histórico integral de sua identidade. Não foram encontrados anexos, CSAT, escalonamento automático, notificações, filtros pessoais persistidos, reabertura, grupos de atendimento, CMDB ou gestão de mudanças. Essas ausências delimitam o escopo atual; não são falhas por si mesmas.

## 5. Oportunidades de Evolução e Roadmap de Melhorias

As propostas mantêm Java 21, Spring Boot 3 e Vanilla JS. Os prazos abaixo são categorias de prioridade, não estimativas de entrega contratadas.

### 5.1 Curto prazo / Quick Wins

| Entrega | Ação concreta | Critério de aceite |
|---|---|---|
| Dicionário de indicadores | Documentar e testar contratos atuais, primeira resposta versus FRT, estado atual versus histórico e denominadores | API, interface e CSV exibem a mesma definição; casos sem amostra e cancelados validados |
| Demonstração reproduzível | Comando restrito a ambiente demo para reconstruir dados e datas, preservando produção | Nova demonstração gera cenários próximos/violados sem editar migration aplicada |
| Fila mais clara | Explicitar escopo dos cards e do Kanban; manter filtros na navegação e permitir ordenações autorizadas no servidor | Sem confundir contagem global com resultado filtrado; ordenações em whitelist |
| Diagnóstico | ID de correlação no ProblemDetail/cabeçalho e logs estruturados sem senhas/tokens | Um erro da interface pode ser localizado no log pelo mesmo ID |
| Segurança de publicação | Rate limit de login, decisão explícita sobre Swagger em produção, HTTPS e procedimentos de segredo/backup | Testes de excesso de tentativas, segredo ausente e restauração em banco separado |
| Automação de qualidade | Pipeline de build/testes Java e browser, perfil PostgreSQL e inventário de dependências | Execução limpa reproduzível e relatórios publicados; sem credenciais reais no pipeline |
| Fotos e identidade | Projeção enxuta para autenticação e revisão do transporte de Base64 | Foto não é carregada para validar Bearer; edição/avatares continuam funcionais |

### 5.2 Médio prazo

| Evolução | Implementação proposta e limites |
|---|---|
| Notificações | Começar por SSE para atualização de fila/alertas e e-mail para eventos relevantes. Usar outbox transacional, retentativas e entrega após commit; proteger cada assinatura pelo escopo do usuário |
| Escalonamento de SLA | Agendador idempotente, política por categoria/prioridade e registro de cada disparo; decidir calendário útil, feriados e pausa antes de alterar a semântica atual |
| CSAT | Avaliação após fechamento, uma resposta por chamado e acesso do solicitante proprietário; indicadores com amostra explícita |
| Anexos | API específica com limites, validação de conteúdo, armazenamento fora do webroot, autorização em download e retenção; foto de usuário não deve ser reutilizada como mecanismo de anexos |
| Kanban interativo | Drag & drop com transições autorizadas no backend, versão concorrente, confirmação e rollback visual; oferecer ação equivalente por teclado e evitar carregar fila ilimitada |
| Filtros pessoais | Persistir consultas favoritas por usuário, incluindo visualização; distinguir preferência pessoal de fila compartilhada |
| Conhecimento | Evoluir vínculo já existente para versionamento editorial, feedback de utilidade e sugestão de artigo ao resolver; preservar referência à versão usada |
| Atendimento em equipe | Grupos, transferência justificada, reabertura com prazo/política e trilha de responsáveis |
| Desempenho/observabilidade | Actuator/Micrometer com acesso restrito, métricas de pool/HTTP/SQL e cache curto de indicadores por filtro, com invalidação/expiração definida |
| Qualidade e arquitetura | Testcontainers PostgreSQL, testes de concorrência/escopo de acesso, contagem SQL, orçamento de latência e extração gradual de políticas dos serviços |

### 5.3 Longo prazo

1. **Catálogo de serviços:** ofertas com formulários específicos, aprovações e políticas próprias, evoluindo o cadastro de categorias existente.
2. **Problemas e mudanças:** vincular incidentes recorrentes a problema/causa raiz e mudanças a avaliação de risco, aprovação e janela de execução.
3. **Ativos/CMDB:** relacionar chamados a equipamentos, serviços e dependências com responsáveis e histórico de configuração.
4. **Identidade corporativa:** OIDC/SSO com provedor externo e MFA, preservando autorização local e definindo política de sessão/revogação.
5. **Auditoria e governança:** trilha de alterações administrativas, retenção, snapshots de identidade e controles contra alteração indevida, definidos conforme necessidade institucional.
6. **Analytics histórico:** snapshots ou eventos para backlog e SLA em datas passadas; agregações incrementais para séries extensas, com reconciliação e metodologia versionada.
7. **Modularização sustentável:** estabelecer limites entre atendimento, identidade, conhecimento e analytics no monolito. Separar serviços somente diante de necessidade operacional demonstrada.

### 5.4 Sequência recomendada e rastreabilidade

Priorizar **consistência dos indicadores e demonstração reproduzível → automação, segurança e diagnóstico → escala e UX da fila → novas capacidades ITSM**. Records DTO, tratamento global de erros, Ctrl+K, testes e vínculo de artigos já existem; o roadmap propõe seu aperfeiçoamento, não sua criação do zero.

Fontes principais para revisão: `pom.xml`; `config/SecurityConfig.java` e `JwtConfig.java`; `application/service/{ChamadoService,AuthService,UsuarioService,CatalogoService,ConhecimentoService,DashboardService,IndicadoresService,ExperienciaService,RelatorioService,FotoTecnico}.java`; `domain/chamado/CicloVidaChamado.java`; `domain/sla/CalculadoraSla.java`; `infrastructure/persistence/{entity,repository,specification}`; `interfaces/web/{controllers,TratamentoErros,ReadinessController}`; `resources/application*.properties`; `resources/db`; `db/showcase`; `resources/static/{index.html,app.js,itsm.js,ui,vendor}`; `src/test/java`; `test/web`; `test/postgres`; `ops`; `executar.ps1`; `docker-compose.yml`. Caminhos Java e resources são relativos a `src/main`, salvo indicação contrária.
