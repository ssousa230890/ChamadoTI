# ChamadoTI — evolução ITSM

Aplicação Java 21 / Spring Boot 3.5.16 com interface web em HTML, CSS e JavaScript puro e modo console. Maven 3.9.11 gerencia o build. Fontes, HTTP, terminal e banco usam Unicode/UTF-8.

## Apresentação do projeto

[Baixar os slides em PDF — apresentação de 5 minutos](docs/apresentacao/ChamadoTI_Apresentacao_Java.pdf) · [Roteiro de fala](docs/apresentacao/ROTEIRO_5_MINUTOS.md) · [Relatório técnico](RELATORIO_TECNICO.md)

A apresentação destaca Java 21 e orientação a objetos, com dois recortes reais de código e capturas da fila, do Kanban e do dashboard.

![Dashboard do ChamadoTI com dados demonstrativos](docs/apresentacao/assets/tela-dashboard.png)

### Executar a partir do GitHub

Com JDK 21 e Maven instalados:

```shell
git clone https://github.com/ssousa230890/ChamadoTI.git
cd ChamadoTI
mvn package
mvn spring-boot:run -Dspring-boot.run.profiles=demo
```

No Windows, com JDK 21 configurado, `./executar.ps1 -Perfil demo` também prepara o Maven local e inicia a aplicação. Acesse `http://localhost:8080`. A base de demonstração inclui `admin@chamadoti.local` com senha `ChamadoTI@2026`; essas contas pertencem à demonstração e não são carregadas pelo perfil `prod`. Configurações de produção e demais perfis estão documentados abaixo.

## Entrega atual: Etapas 1 a 4 — sistema ITSM

A base foi reorganizada no padrão Maven e passou a usar Spring Data JPA, Hibernate, H2 em arquivo e Flyway. O perfil `prod` está preparado para PostgreSQL. Os modelos de domínio continuam sem anotações JPA.

A Etapa 2 acrescenta login JWT, BCrypt, permissões por perfil, gestão de usuários, troca de senha, revogação de tokens e autenticação do console. A página inclui login e painel administrativo. A Etapa 3 acrescenta estados ITSM, SLA, histórico, artigos, configuração de categorias e dashboard no backend, além do console. A Etapa 4 integra as telas dos módulos, filtros avançados e documentação Swagger com Bearer JWT.

### Apresentação das telas de chamados

Os quatro cards do resumo também filtram a fila pelo status. Clique novamente no card ativo, ou em **Total de chamados**, para limpar somente o status. A busca e os filtros avançados são preservados, com retorno à primeira página. O destaque acompanha o seletor de Status e a limpeza de filtros; estados sem card correspondente deixam todos desmarcados. Os botões funcionam com Tab, Enter e Espaço e informam a seleção por `aria-pressed`. Os contadores continuam representando os totais visíveis para o perfil, sem serem reduzidos pelo filtro da fila. Teste: `node test/web/cards-status.cjs`.

A fila usa a largura disponível, com tabela de protocolos, categoria/solicitante, responsável e prazo de resolução. O Kanban apresenta cartões por etapa, contadores, prioridade, categoria e SLA, com rolagem própria nas colunas. O formulário de abertura fica abaixo da fila e está dividido em problema, solicitante e classificação; o botão **Novo chamado** leva diretamente até ele. Os detalhes agrupam descrição, dados do atendimento, prazos, solução e ações. Os componentes acompanham os temas claro/escuro e se adaptam ao celular, mantendo a rolagem das tabelas dentro do painel.

### Fotos dos técnicos

Em **Usuários → Cadastrar usuário**, selecione o perfil **TECNICO** para anexar uma foto opcional. A edição permite substituir ou remover a imagem; salvar sem escolher outro arquivo preserva a foto atual. São aceitos JPG/PNG de até 1 MB e no máximo 4096 pixels por lado/8 megapixels. O servidor valida o conteúdo, recorta o centro e gera um retrato JPEG de 256 × 256 sem os metadados originais. A foto fica no banco e acompanha os backups; não depende do caminho do arquivo no computador. Apenas administradores alteram esses cadastros. A equipe vê as fotos nos usuários, avatares da fila e ranking, com iniciais como alternativa.

Na API, `foto` contém uma data URL: omitido/null preserva a imagem na atualização, string vazia remove, JPG/PNG válido substitui. O envio ocorre junto ao cadastro/edição, na mesma transação. A migration aditiva V6 mantém os usuários existentes sem foto. Teste reproduzível da interface: `node test/web/fotos.cjs`.

### Paleta corporativa e temas

Os gráficos usam Chart.js **4.4.8** (CDN com SRI e alternativa local offline). `ui/chart-theme.js` lê os tokens e expõe `window.ChamadoTIChartTheme`; a troca de tema atualiza as instâncias existentes com `update('none')`, preservando a visibilidade das séries. `ui/charts.js` controla as instâncias por canvas e as destrói antes de substituir dados. A evolução usa gradientes leves e pontos somente no hover; a rosca mostra o total; categorias usam barras horizontais; os gráficos oferecem tooltips em português e tabelas equivalentes. Durante a consulta, cada gráfico mostra um skeleton; sem valores positivos, seu canvas fica oculto e o card informa ausência de dados. Falhas de API/biblioteca têm mensagem própria e permitem tentar novamente.

No gráfico de SLA de resolução, **Dentro do prazo** soma resoluções cumpridas e pendências ainda fora da janela de risco; **Em risco** usa os chamados ativos a partir de 80% do prazo consumido, antes do vencimento; **Violado** soma resoluções atrasadas e pendências já vencidas. São grupos mutuamente exclusivos, por prioridade (Crítica → Alta → Média → Baixa). O campo novo `slaPorPrioridade[].proximosVencimento` é um subconjunto de `pendentes`, preservando o contrato dos campos anteriores. Os percentuais do tooltip usam o total desses três grupos da prioridade, incluindo metas futuras; não são o percentual global do KPI, que continua excluindo metas futuras pendentes. Cancelados não entram. Testes: `node test/web/graficos.cjs` e `node test/web/indicadores.cjs`.

`src/main/resources/static/ui/tokens.css` concentra todas as cores da aplicação, incluindo gráficos, sobreposições e sombras. Os arquivos de layout consomem variáveis; `ui/components.css` define os contratos compartilhados de botões, inputs, badges, tabelas e navegação. O tema claro é o padrão e a escolha manual permanece salva no navegador. O tema escuro utiliza os mesmos contratos, com superfícies azul-grafite e cores semânticas translúcidas.

Azul identifica ações; vermelho, violações/críticos; âmbar, prioridade alta/alertas; sky, informação/em atendimento; verde, resolução; cinza, fechado/cancelado/aguardando. Cor nunca substitui o rótulo textual. Protocolos usam fonte monoespaçada. Fundos e bordas seguem a paleta Slate; textos pequenos de badges usam variantes mais escuras que as cores-base sugeridas para alcançar contraste AA. Placeholders claros usam Slate 500 em vez de Slate 400 pelo mesmo motivo. As bordas sutis seguem a especificação visual e o foco é indicado por anel azul.

`node test/web/tema.cjs` verifica contraste mínimo de 4,5:1 dos pares de texto e badges, padrão claro com sistema operacional escuro, persistência da preferência, gráficos nos dois temas, módulos administrativos e layout móvel. Esse teste direcionado não representa uma certificação completa WCAG AA/AAA.

## Executar

Na pasta `ChamadoTI`:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\executar.ps1
```

Acesse **http://127.0.0.1:8080**. O terminal deve permanecer aberto; `Ctrl+C` encerra o servidor. No VS Code, `F5` usa **Executar ChamadoTI**, já atualizado para o novo pacote.

O script encontra o JDK em `JAVA_HOME` ou `%LOCALAPPDATA%\Java\jdk-21`, valida Java 21, baixa Maven quando necessário, verifica o SHA-512 do download e executa `clean package` com os testes. Na primeira execução é necessária conexão com a internet. O build limpo evita empacotar classes antigas depois da reorganização.

```powershell
# Apenas compilar e testar:
powershell -NoProfile -ExecutionPolicy Bypass -File .\executar.ps1 -SomenteCompilar
# Console, com o mesmo banco e os mesmos serviços Spring:
powershell -NoProfile -ExecutionPolicy Bypass -File .\executar.ps1 -Console
# Porta alternativa:
powershell -NoProfile -ExecutionPolicy Bypass -File .\executar.ps1 -Porta 8081
```

Com Maven já instalado:

```sh
mvn clean package
java -Xms32m -Xmx192m -XX:+UseSerialGC -jar target/chamadoti-1.0.0.jar
java -Xms32m -Xmx192m -XX:+UseSerialGC -jar target/chamadoti-1.0.0.jar --console
```

## Banco padrão e migrations

### Dashboard executivo e operacional avançado

`GET /api/indicadores` é exclusivo de **ADMIN**, com JWT e validação da conta ativa.
Os endpoints anteriores `/api/dashboard` e `/api/dashboard/executivo` continuam
disponíveis com seus contratos anteriores.

Filtros: `periodo=HOJE|7D|30D|90D|MES_ATUAL|ANO_ATUAL|TODOS` (padrão `30D`),
`categoriaId` e `tecnicoId`. `inicio`/`fim` ISO locais permitem um intervalo
personalizado, com início incluído e fim excluído. O servidor usa o fuso
configurado em `chamadoti.time-zone`. Os períodos em dias incluem o dia atual;
mês/ano atual começam no primeiro dia. O fim não pode estar no futuro.

Exemplo: `/api/indicadores?periodo=90D&categoriaId=4&tecnicoId=2`.
O DTO retorna `kpis`, `anterior`, `variacoes`, `evolucaoDiaria`, `evolucaoMensal`,
`categorias`, `porStatus`, `porPrioridade`, `slaPorPrioridade`, `tecnicos` e
`metodologia`, além dos limites das janelas e rótulos formatados.

- **Volume, estados e categorias:** chamados abertos no intervalo, inclusive
  cancelados no volume. Aberto significa qualquer estado ainda ativo, incluindo
  triagem, atendimento e espera. São estados atuais, não snapshots do passado.
- **Críticos gerenciais:** chamados ativos com prioridade **ALTA ou CRITICA**.
  Não existe enum `URGENTE` no domínio; os nomes originais foram preservados.
- **SLA global:** percentual das metas de primeira resposta pública e resolução
  já concluídas ou vencidas. Uma meta futura pendente não é tratada como cumprida.
  Violados/próximos contam chamados ativos uma vez, sem duplicação por meta;
  um violado não é contado também como próximo. A barra de 95% é referência
  visual, sem alterar os prazos ou regras de SLA do sistema.
- **MTTR e ranking:** resoluções ocorridas no intervalo, mesmo que a abertura
  seja anterior. Fechamento não duplica uma resolução. O ranking ordena por
  resoluções decrescentes, MTTR crescente e nome; inclui técnicos sem resoluções.
- **FRT:** abertura até o primeiro início de `EM_ATENDIMENTO` registrado no
  histórico (não confundir com a primeira mensagem pública). Só entram inícios
  ocorridos no período. Dados legados sem esse evento não ganham datas inventadas.
- **Carga ativa:** chamados atualmente em `EM_ATENDIMENTO` por técnico, inclusive
  aberturas antigas, com os filtros de categoria/técnico aplicados.
- **Comparação:** intervalo anterior com a mesma duração. Variações são percentuais,
  exceto SLA, em pontos percentuais. Base anterior zero ou ausência de amostra
  produz `null`, não infinito/100%. `TODOS` não apresenta comparação.
- **Séries:** até 30 dias e uma janela de 12 meses até o fim selecionado, em ordem
  crescente, com lacunas preenchidas por zero. Os valores respeitam o intervalo
  filtrado, inclusive na janela mensal. Aberturas e resoluções usam suas respectivas datas. A taxa
  mensal é o SLA das resoluções daquele mês; sem resoluções, o percentual é `null`.
- Cancelados não entram nos cálculos de SLA, MTTR, FRT ou produtividade.

As consultas usam projeções JPQL e parâmetros `LocalDateTime`; as agregações e
calendários usam `java.time`, sem `DATE_TRUNC`, `DATEDIFF` ou funções específicas
de H2/PostgreSQL. O histórico de início de atendimento é consultado na mesma
projeção, sem carregar relações por chamado.

A interface usa `ui/dashboard.js`, `ui/charts.js` e `ui/dashboard.css`, mantendo
HTML/CSS/ES modules puros e Chart.js 4.4.8 com SRI e fallback local. Inclui filtros
dinâmicos, proteção contra respostas fora de ordem, skeletons, KPIs com SVG,
alternância dia/mês, rosca com total central, categorias clicáveis, barras de SLA,
ranking com Top 3, temas e tabelas acessíveis. Os atalhos de categoria/status abrem
a **fila atual** com os filtros correspondentes; o intervalo permanece no dashboard.
O CSV de resumo contém BOM UTF-8, aspas escapadas e proteção contra fórmulas.

**Carga ampliada:** V5 (`db/showcase/V5__historico_e_equipe_demonstracao.java`)
acrescenta nove chamados à V4, totalizando **24 exemplos** em uma base nova,
distribuídos pelos últimos seis meses e pelos últimos dias, com três técnicos.
Camila Sousa (`camila@chamadoti.local`, Redes) e Rafael Lima
(`rafael@chamadoti.local`, Sistemas) usam a senha demonstrativa `ChamadoTI@2026`.
Há resoluções entre 65 e 540 minutos, inclusive casos fora da meta. Os registros
anteriores não são reescritos e o perfil de produção permanece sem esse seed.
Selecione **Tudo → Por mês** para apresentar o histórico completo da equipe.
As datas da V4 continuam avançando após a primeira aplicação; use uma base nova
em pasta separada para um novo ensaio com os dois alertas críticos iniciais.

Validação específica: `node test/web/indicadores.cjs` cobre filtros, resposta
fora de ordem, loaders, diário/mensal, ranking, CSV, atalhos, temas, celular e
gráficos com CDN bloqueada. O teste de V4 é isolado com `spring.flyway.target=4`;
os testes do endpoint novo validam a carga V5 completa e as regras de agregação.

A apresentação local inclui a migration Java **V4__cenarios_demonstracao**, em
`src/main/java/db/showcase/`, carregada pela location `classpath:db/showcase`.
Ela acrescenta **15 chamados**, sem apagar registros existentes, e quatro artigos
publicados. As datas são calculadas na primeira aplicação, usando o fuso
`chamadoti.time-zone` (padrão `America/Sao_Paulo`) e o mesmo binding UTC do Hibernate.
As migrations anteriores permanecem intactas.

Distribuição: 1 aberto, 1 em triagem, 5 em atendimento, 1 aguardando usuário,
3 resolvidos, 3 fechados e 1 cancelado. Os cinco atendimentos incluem os três incidentes críticos.
Seis conclusões possuem artigo da mesma categoria vinculado e solução registrada.
Os registros cobrem os últimos 15 dias, com histórico público de abertura,
triagem, resposta e conclusão conforme o estado. Todos pertencem à conta
`solicitante@chamadoti.local`; atendimentos usam `tecnico@chamadoti.local`.

Na aplicação da V4, dois incidentes críticos ficam próximos do vencimento de
resolução (aproximadamente **35 e 45 minutos restantes**) e um já está violado
(cerca de uma hora). As primeiras respostas desses três casos estão no prazo.
**Os relógios continuam correndo:** a migration executa uma única vez e não
reposiciona datas a cada reinício. Para ensaiar novamente com prazos novos,
extraia o pacote em uma **nova pasta**, sem copiar `dados/`; preserve a base anterior.
O perfil `prod` não carrega a V4 nem as contas demonstrativas. Testes de fluxo
e importação legada usam somente `classpath:db/migration,classpath:db/demo`.
Em base já utilizada, os indicadores também incluem os chamados anteriores.
Lista e Kanban carregam 20 chamados por página, permitindo ver toda a carga
demonstrativa e os sete estados na primeira página de uma base nova.
Validação da carga: **41 testes Java aprovados**. Com o JAR compilado, execute
`node test/web/demonstracao.cjs` para verificar o Dashboard e as sete colunas do
Kanban em uma base temporária isolada (requer o Playwright/Edge do ambiente de testes).
Para levar esta versão à banca, gere novamente o pacote com `./executar.ps1 -Empacotar`;
um ZIP gerado anteriormente não recebe as alterações do código automaticamente.

O H2 cria `dados/chamadoti_db.mv.db` automaticamente, a partir do diretório de execução. O script e o F5 usam a pasta `ChamadoTI`. Não há necessidade de instalar um servidor de banco.

- `db/migration/V1__estrutura_itsm.sql`: tabelas `usuario`, `categoria`, `regra_sla`, `artigo`, `chamado`, `historico`, `sequencia_protocolo` e `importacao_legada`, com chaves estrangeiras, índices e restrições.
- `db/demo/V2__carga_inicial.sql`: categorias, regras iniciais de SLA e três usuários demonstrativos com hash BCrypt.
- `db/prod/V2__carga_inicial.sql`: categorias e regras iniciais, sem usuários com senhas demonstrativas.
- `spring.jpa.hibernate.ddl-auto=validate`: Hibernate valida; somente Flyway cria e evolui o esquema.

As cargas V2 local e prod pertencem a bancos distintos. Não troque o perfil sobre o mesmo banco já migrado: os conteúdos das cargas são diferentes e o Flyway verificará seus checksums. Novas alterações devem ser feitas por novas migrations, nunca editando as que já foram aplicadas.

Contas locais disponíveis na tela de login e no console:

| Perfil | E-mail | Senha demonstrativa |
| --- | --- | --- |
| ADMIN | admin@chamadoti.local | ChamadoTI@2026 |
| TECNICO | tecnico@chamadoti.local | ChamadoTI@2026 |
| SOLICITANTE | solicitante@chamadoti.local | ChamadoTI@2026 |

As senhas são exclusivamente demonstrativas e esses usuários não são criados pelo perfil `prod`. Entre como ADMIN para cadastrar contas reais, editar perfis, desativar contas e redefinir senhas. O solicitante dos novos chamados é sempre a conta autenticada; dados de nome/e-mail enviados no pedido não alteram a identidade.

O H2 embarcado permite um processo por arquivo. Encerre o modo web antes de executar o console no mesmo banco. Para múltiplos processos, use PostgreSQL; não desative os bloqueios do H2.

## Importar os chamados antigos

O arquivo `dados/chamados.tsv` foi preservado. A importação é **explícita**, exige banco sem chamados e cria uma cópia `chamados.tsv.antes-jpa.bak`. Para importar e iniciar:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\executar.ps1 -ImportarLegado
```

Ou, com o JAR já compilado:

```sh
java -jar target/chamadoti-1.0.0.jar --chamadoti.importacao.habilitada=true
```

O caminho pode ser informado com `--chamadoti.importacao.arquivo=/caminho/chamados.tsv`.

A operação preserva IDs, dados textuais e data de abertura; também avança a sequência para evitar colisões futuras. Todos os registros são importados na mesma transação. Em caso de erro, chamados e histórico são revertidos. O checksum e a origem ficam registrados: repetir a importação do mesmo arquivo não duplica dados; um arquivo já importado e depois alterado é rejeitado.

Solicitantes antigos são identificados pelo e-mail normalizado. Técnicos antigos não tinham e-mail/conta: recebem uma identidade técnica determinística e inativa, baseada no nome e na especialidade, para posterior reconciliação administrativa. Novas identidades legadas recebem senhas aleatórias com BCrypt e ficam inativas. Não é possível inferir sua identidade autenticada ou datas históricas de resolução a partir do TSV; essas limitações são registradas no histórico de importação, sem inventar datas.

O repositório TSV permanece exclusivamente no módulo de importação. Web e console agora usam o repositório JPA. Foi guardado um backup da base anterior em `dados/backup-etapa1-*.zip`.

## PostgreSQL — perfil prod

Configure as variáveis no terminal antes de iniciar:

```powershell
$env:DB_URL = 'jdbc:postgresql://localhost:5432/chamadoti'
$env:DB_USER = 'chamadoti'
$env:DB_PASSWORD = '<sua-senha>'
# Chave aleatória de 32 bytes (configure como segredo do ambiente):
$bytes = New-Object byte[] 32
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
$env:JWT_SECRET_BASE64 = [Convert]::ToBase64String($bytes)
# Somente na primeira inicialização sem administrador ativo:
$env:BOOTSTRAP_ADMIN_EMAIL = 'admin@empresa.com'
$env:BOOTSTRAP_ADMIN_PASSWORD = '<senha-forte-com-12-ou-mais-caracteres>'
powershell -NoProfile -ExecutionPolicy Bypass -File .\executar.ps1 -Perfil prod
```

O banco deve existir e o usuário deve ter as permissões necessárias para executar as migrations. O driver PostgreSQL e o módulo Flyway correspondente já estão incluídos. O perfil exige as variáveis de banco e `JWT_SECRET_BASE64`; credenciais não ficam no repositório. Guarde a chave JWT no gerenciador de segredos e reutilize-a nos reinícios. Não gere uma chave nova a cada execução. O bootstrap cria o primeiro administrador com BCrypt, somente quando não existe ADMIN ativo; não redefine uma conta existente. Remova as variáveis de bootstrap depois da primeira inicialização.

O perfil foi homologado em PostgreSQL 16.16 real, com migrations, validação Hibernate e fluxos nos três perfis. A publicação externa ainda exige configurar HTTPS, credenciais próprias, backup e acesso de rede conforme o ambiente de destino. O servidor continua limitado a `127.0.0.1` e o console H2 permanece desabilitado.

## Organização

```text
src/main/java/br/com/chamadoti/
  Main.java
  config/                       composição Spring e importação opcional
  domain/chamado/               records e enums do domínio
  domain/exception/             erros de regras de negócio
  domain/repository/            contrato do repositório
  application/service/          casos de uso transacionais
  infrastructure/persistence/   adaptador JPA, entidades, repositories e mapper
  infrastructure/migration/     leitura TSV e importação transacional
  interfaces/web/               REST e tratamento de erros
  interfaces/console/           Scanner e menu de console
src/main/resources/
  application.properties
  application-prod.properties
  db/migration/                 esquema comum
  db/demo/                      seed local
  db/prod/                      seed de produção
  static/                       index.html, style.css, app.js
src/test/java/                  testes web, banco, migrations e importação
```

Os serviços usam transações e o banco gera IDs por sequência. As entidades possuem `@Version` para detecção de escrita concorrente. A API usa classificação completa e indicadores dinâmicos de SLA. Atualizações de um chamado adquirem bloqueio transacional no banco para impedir transições concorrentes incompatíveis. As operações do chamado e seu histórico são confirmadas ou revertidas na mesma transação.

## Testes

`executar.ps1 -SomenteCompilar` ou `mvn clean verify` executam os testes:

- Endpoints, ciclo de vida atual, mensagens com acentos e aberturas concorrentes.
- Flyway V1/V2, seeds e ausência de contas demonstrativas na carga prod.
- Persistência em H2 arquivo após reabrir conexão e restrições relacionais.
- Importação sem duplicação, preservação do arquivo, avanço de IDs e rollback integral em caso de falha.

Os testes isolam os dados em bancos em memória ou diretórios temporários. A carga prod também possui homologação em PostgreSQL 16 real, descrita ao final deste documento.
## Segurança — Etapa 2

A API usa Spring Security com Bearer JWT HS256, sem sessão HTTP e sem cookies de autenticação. Cada token dura 15 minutos e valida assinatura, expiração, emissor e audiência. O perfil e a situação da conta são consultados no banco a cada requisição. Troca/redefinição de senha, edição da conta, desativação e logout incrementam a versão de autenticação e revogam os tokens anteriores.

No ambiente local, uma chave aleatória é criada em `dados/jwt.key` e reutilizada nos reinícios. Não publique esse arquivo. No perfil prod, a aplicação exige `JWT_SECRET_BASE64`, com pelo menos 32 bytes aleatórios decodificados; não há chave padrão nem fallback para arquivo. Rotacionar a chave invalida todos os tokens assinados com a anterior.

A interface mantém o token apenas em memória: recarregar a página exige novo login. O botão Sair revoga todas as sessões da conta. Não existe refresh token. As senhas nunca são retornadas pela API; o banco contém hashes BCrypt com custo 12. Novas senhas exigem ao menos 12 caracteres e no máximo 72 bytes UTF-8.

### Permissões atuais

| Ação | SOLICITANTE | TECNICO | ADMIN |
| --- | --- | --- | --- |
| Abrir chamado para a própria conta | Sim | Sim | Sim |
| Consultar chamados | Somente próprios | Todos | Todos |
| Cancelar chamado permitido pelo estado atual | Somente próprios | Todos | Todos |
| Atribuir responsável após triagem | Não | Assume para si | Escolhe técnico/admin ativo |
| Resolver chamado em atendimento | Não | Sim | Sim |
| Listar técnicos ativos | Não | Sim | Sim |
| Cadastrar/listar/editar usuários e perfis | Não | Não | Sim |
| Redefinir senha de outro usuário | Não | Não | Sim |
| Alterar a própria senha | Sim | Sim | Sim |

A autorização é verificada no servidor com `@PreAuthorize` nos serviços e checagem de propriedade. Esconder um botão não é um controle de segurança. Não há cadastro público nem exclusão física de usuários; a desativação preserva os relacionamentos históricos. O último administrador ativo não pode ser removido, e o administrador não pode desativar ou rebaixar sua própria conta.

Comentários, notas internas, confirmação de fechamento e transições ITSM estão implementados na Etapa 3, com as mesmas verificações de perfil e propriedade.

### Endpoints de autenticação e usuários

| Método | Rota | Acesso |
| --- | --- | --- |
| POST | `/api/auth/login` | Público: `{ "email": "...", "senha": "..." }` |
| GET | `/api/auth/me` | Autenticado |
| PUT | `/api/auth/senha` | Autenticado: `senhaAtual`, `novaSenha` |
| POST | `/api/auth/logout` | Autenticado; revoga sessões |
| GET | `/api/usuarios?page=0&size=10` | ADMIN; paginação limitada a 100 itens |
| GET | `/api/usuarios/{id}` | ADMIN |
| POST | `/api/usuarios` | ADMIN: `nome`, `email`, `senha`, `perfil`, `especialidade` |
| PUT | `/api/usuarios/{id}` | ADMIN: `nome`, `perfil`, `especialidade`, `ativo` |
| PUT | `/api/usuarios/{id}/senha` | ADMIN: `senha` |
| GET | `/api/usuarios/tecnicos` | TECNICO e ADMIN |

A abertura de chamado aceita `titulo`, `descricao` e `prioridade`. Campos antigos `nome` e `email` são ignorados na identificação do solicitante. A atribuição usa `{ "tecnicoId": 2 }` para escolha administrativa ou `{}` para assumir com a própria conta.

Envie `Authorization: Bearer <token>` nas chamadas protegidas. Os erros seguem `application/problem+json` (`ProblemDetail`), com `type`, `title`, `status`, `detail` e `instance`: 400 para entrada inválida, 401 para autenticação, 403 para permissão, 404 para registro inexistente, 409 para conflito e 422 para regra de negócio.

### Console autenticado

`executar.ps1 -Console` solicita e-mail e senha antes de abrir o menu. Usa as mesmas contas, banco e serviços protegidos do modo web. Há até três tentativas por execução. Em terminal com `System.console()` a senha não é exibida; quando esse recurso não está disponível (por exemplo, entrada redirecionada), utiliza `Scanner`. Não passe senhas como argumentos de linha de comando.

### Verificações de segurança

Os testes cobrem login correto/incorreto, ausência de autenticação, JWT adulterado/expirado/audiência inválida, hashes BCrypt, isolamento dos solicitantes, restrições de técnicos, administração, revogação por alteração de perfil/senha/desativação/logout, serviços chamados diretamente, console autenticado e configuração inicial de produção. A etapa 4 acrescenta testes em navegador; a homologação em PostgreSQL real foi concluída na finalização Enterprise, descrita abaixo.

Referência: [validação JWT no Spring Security 6.5](https://docs.spring.io/spring-security/reference/6.5/servlet/oauth2/resource-server/jwt.html).
## Domínio ITSM — Etapa 3

### Classificação e protocolo

Cada chamado recebe tipo (`INCIDENTE`, `REQUISICAO_SERVICO` ou `DUVIDA`), categoria, impacto, urgência, prioridade e protocolo. Os prefixos são `INC`, `REQ` e `DUV`. Exemplo: `REQ-2026-0042`.

A parte numérica usa a sequência global de IDs do banco, compartilhada entre tipos e anos. Não é reiniciada anualmente. Isso preserva os protocolos legados e evita colisões entre instâncias, inclusive em aberturas concorrentes; lacunas na numeração são normais em transações revertidas. A tabela de sequência por ano/tipo prevista no esquema permanece reservada e não é usada nesta versão.

A prioridade inicial é calculada pela matriz abaixo. Técnicos e administradores podem definir outra prioridade na abertura; alterações posteriores exigem justificativa e geram auditoria.

| Impacto / Urgência | Baixa | Média | Alta |
| --- | --- | --- | --- |
| Baixo | BAIXA | MEDIA | MEDIA |
| Médio | MEDIA | MEDIA | ALTA |
| Alto | MEDIA | ALTA | CRITICA |

### Máquina de estados

```text
ABERTO -> EM_TRIAGEM -> EM_ATENDIMENTO -> RESOLVIDO -> FECHADO
                             |    ^
                             v    |
                        AGUARDANDO_USUARIO
```

- A equipe inicia a triagem. A atribuição de um técnico inicia o atendimento; não há salto direto de ABERTO para atendimento.
- Aguardar usuário é opcional. O técnico pode retomar o atendimento; uma resposta pública do solicitante também o retoma automaticamente.
- Resolver exige solução não vazia. É possível vincular um artigo publicado da mesma categoria.
- O solicitante do chamado ou ADMIN confirma o fechamento. Um técnico que não seja o solicitante não pode fechar em nome dele.
- ABERTO, EM_TRIAGEM, EM_ATENDIMENTO e AGUARDANDO_USUARIO podem ser cancelados, respeitando o acesso ao chamado.
- RESOLVIDO só pode ir para FECHADO. FECHADO e CANCELADO são finais. Não há reabertura nesta versão.

As transições permitidas e os pré-requisitos ficam em `domain/chamado/CicloVidaChamado.java`, sem dependência de Spring ou JPA. A máquina é verificada no servidor e no domínio; botões não substituem essas regras.

### SLA

Os prazos são contínuos, sem calendário comercial e sem pausa ao aguardar usuário. O limite de primeira resposta e o limite de resolução são calculados na abertura, usando a regra da categoria/prioridade. Alterar uma regra não modifica silenciosamente os chamados já existentes.

Ao reclassificar prioridade, os prazos são recalculados **a partir da abertura original**, sem reiniciar o relógio, e a justificativa fica no histórico. O indicador é calculado quando a API é consultada:

- `NO_PRAZO`: menos de 80% do período transcorrido, ou conclusão até o limite.
- `PROXIMO_VENCER`: a partir de 80% do período e antes do vencimento.
- `VIOLADO`: limite atingido sem conclusão ou conclusão após o limite.

A atribuição e as notas internas não marcam a primeira resposta. Um comentário público da equipe ou a própria solução pública a marcam. Após conclusão, o resultado do SLA fica congelado na data efetiva da conclusão.

Cancelados não participam das taxas. Registros legados resolvidos sem data de resolução não têm MTTR inventado: são contabilizados separadamente no dashboard e recebem `slaAplicavel=false`, assim como cancelados.

A aplicação usa `Clock` injetável e a zona `America/Sao_Paulo` por padrão, ajustável com `CHAMADOTI_TIME_ZONE`. Os timestamps de negócio retornados pela API são datas/horas locais dessa zona, preservando o formato da base anterior. JWT continua usando instantes UTC. As consultas de métricas usam a mesma conversão temporal do Hibernate que os chamados.

### Histórico e auditoria

Abertura, status, responsável e prioridade geram eventos com autor, horário e valores anterior/novo. Comentários públicos e notas internas usam o mesmo histórico, com visibilidade distinta. As alterações do chamado e seu histórico são transacionais.

O solicitante só vê eventos públicos dos próprios chamados. Notas internas e registros internos de importação são filtrados **na consulta SQL**, inclusive na contagem da paginação. O histórico não possui endpoints de edição ou exclusão. Chamados FECHADOS/CANCELADOS não aceitam novas interações.

### Artigos, categorias e configuração

A equipe pode criar, consultar, editar e excluir artigos. Solicitantes veem somente os publicados. Artigos referenciados por soluções não podem ser excluídos fisicamente; podem ser despublicados. A solução textual registrada no chamado permanece independente de alterações futuras no artigo.

ADMIN cria/edita/desativa categorias e configura regras de SLA. Cada nova categoria recebe as quatro regras iniciais. Categoria inativa não pode receber novas solicitações. Desativar não remove chamados anteriores.

### Dashboard

`GET /api/dashboard` é exclusivo de ADMIN. Aceita `inicio` e `fim` em formato ISO de data/hora local. O intervalo inclui início e exclui fim. Por padrão considera chamados **abertos nos últimos 30 dias**; os indicadores usam essa mesma população, não a data de resolução.

Retorna contagem por status, críticos ainda não encerrados, violações entre chamados em andamento, MTTR em minutos e taxas separadas de primeira resposta e resolução. As taxas consideram somente conclusões com data conhecida e informam seus denominadores. Quando não há amostra, retornam `null`, não 100%. Cancelados são excluídos das taxas e do MTTR. Resolvidos legados sem data aparecem em `resolvidosSemData`.

### API e paginação

`GET /api/chamados` passou a retornar uma página: use `content`, `totalElements`, `totalPages`, `number`, `first` e `last`. Parâmetros `page` (inicia em 0) e `size` (máximo 100). A ordenação é por ID decrescente; histórico é crescente.

Filtros combináveis: `protocolo`, `texto` (título/descrição/protocolo), `status`, `prioridade`, `categoriaId` e `tecnicoId`. A consulta usa `JpaSpecificationExecutor`. O escopo do solicitante é sempre acrescentado pelo servidor, mesmo quando outros filtros são enviados.

| Método | Caminho | Uso |
| --- | --- | --- |
| POST | `/api/chamados` | `titulo`, `descricao`, `tipo`, `categoriaId`, `impacto`, `urgencia`, prioridade opcional para equipe |
| POST | `/api/chamados/{id}/status` | `status`, `solucao` opcional, `artigoId` opcional |
| POST | `/api/chamados/{id}/tecnico` | `{}` para assumir; `tecnicoId` para ADMIN atribuir |
| POST | `/api/chamados/{id}/resolver` | `resolucao`, `artigoId` opcional |
| POST | `/api/chamados/{id}/cancelar` | Cancelar respeitando estado e propriedade |
| PUT | `/api/chamados/{id}/prioridade` | `prioridade`, `justificativa` |
| GET | `/api/chamados/{id}/historico` | Histórico paginado conforme permissões |
| POST | `/api/chamados/{id}/comentarios` | `conteudo`, `interno` opcional (padrão false) |
| GET/POST | `/api/categorias` | Listar / criar categoria |
| PUT | `/api/categorias/{id}` | `nome`, `descricao`, `ativa` |
| GET/PUT | `/api/categorias/{id}/sla` | Listar / configurar `prioridade`, `primeiraRespostaMinutos`, `resolucaoMinutos` |
| GET | `/api/artigos` | Página com filtros `texto` e `categoriaId` |
| GET/PUT/DELETE | `/api/artigos/{id}` | Consultar / editar / excluir artigo |
| POST | `/api/artigos` | `categoriaId`, `titulo`, `conteudo`, `publicado` |
| GET | `/api/dashboard` | Métricas gerenciais para ADMIN |

O console agora oferece classificação, consulta paginada, transições, fechamento, comentários/notas, histórico, pesquisa/criação de artigos, reclassificação, dashboard e consulta/configuração de SLA, sempre com as permissões dos mesmos serviços web.

A interface web recebeu a adaptação necessária para os novos contratos: classificação, paginação, triagem, espera/retomada, fechamento, comentários, histórico e indicação visual do SLA. A Etapa 4 conclui as telas de artigos, configurações e indicadores, os filtros avançados e o Swagger, descritos abaixo.

### Migration e validação

A migration `V3__evolucao_itsm.sql` acrescenta data de cancelamento e índices. V1 e V2 não foram alteradas. Antes da atualização do banco do projeto foi criada uma cópia `dados/chamadoti_db.mv.db.antes-etapa3-*.bak`, com o servidor desligado.

Os testes exercitam todas as combinações de estados, solução/técnico obrigatórios, limites do SLA, classificação, fluxo até o fechamento, notas internas, configuração de categorias, CRUD de artigos, filtros, paginação, protocolos e atribuições concorrentes, prazos preservados e métricas com relógio controlado.

## Interface integrada — Etapa 4

Após o login, a navegação apresenta os módulos permitidos ao perfil:

| Tela | Perfis | Uso |
| --- | --- | --- |
| Chamados | Todos | Abertura classificada, filtros por texto, protocolo, status, prioridade e categoria, paginação, comentários e histórico. A equipe também filtra por técnico, assume chamados, reclassifica prioridade com justificativa e resolve selecionando um artigo publicado da mesma categoria. |
| Base de conhecimento | Todos | Pesquisa por texto/categoria e leitura. Técnicos e administradores criam, editam, publicam/despublicam e excluem artigos não vinculados. Solicitantes só veem publicados. |
| Indicadores | ADMIN | Período de abertura, distribuição por status, críticos, violações, cumprimento de SLA e MTTR, com denominadores e indicação de ausência de amostra. |
| Categorias e SLA | ADMIN | Cadastro, edição, ativação/desativação e configuração de prazos em minutos por prioridade. |
| Usuários | ADMIN | Cadastro, edição de perfil/especialidade, desativação e redefinição de senha. |

O histórico diferencia notas internas e interações públicas e permite avançar/voltar nas páginas. Prazos e conclusões de SLA aparecem em “Prazos e classificação”, além dos destaques verde, amarelo e vermelho. Os indicadores de SLA são recalculados pelo servidor a cada consulta; use Atualizar para obter os valores atuais.

O JWT é mantido **somente em memória**, sem armazenamento do token em localStorage/sessionStorage. Recarregar a página pede novo login. Logout e alterações de senha/perfil revogam tokens no servidor. Erros 401 retornam à tela de acesso; erros de validação são apresentados no formulário/modal. Textos de usuários e artigos são renderizados com `textContent`, sem interpretar HTML. A autorização continua sendo verificada no backend.

### OpenAPI / Swagger

Acesse **http://127.0.0.1:8080/swagger-ui/index.html** ou o link API na navegação. A especificação JSON está em `/v3/api-docs`. O SpringDoc 2.10.1 pertence à faixa compatível com Boot 3.5, conforme a [matriz oficial](https://springdoc.org/v2/).

1. Execute `POST /api/auth/login` com e-mail e senha.
2. Copie somente `accessToken` da resposta.
3. Clique em **Authorize**, cole o token sem o prefixo `Bearer` e autorize.
4. Execute as operações permitidas ao perfil; a autorização não é persistida ao recarregar o Swagger.

A documentação é pública, mas as operações da API continuam protegidas. A política de conteúdo da aplicação permanece restrita a recursos locais; apenas o Swagger permite os estilos inline necessários à sua interface. Para desativar a documentação em uma implantação, defina `SPRINGDOC_API_DOCS_ENABLED=false` e `SPRINGDOC_SWAGGER_UI_ENABLED=false`.

### Validação da entrega

O comando `executar.ps1 -SomenteCompilar` executa os **40 testes Java**, incluindo os testes da especificação OpenAPI, JWT, permissões, domínio, persistência e fluxos ITSM, e gera o JAR executável. O console usa os mesmos serviços protegidos. Não há migration nova na etapa 4.

Há também um teste de navegador reproduzível em `test/web/fluxo-itsm.cjs`. Ele usa Node.js 20+, Playwright e Microsoft Edge instalado, inicia uma instância com porta livre e **H2 em memória**, e encerra a instância ao concluir. Não acessa o banco local nem requer um servidor já aberto. Execute após compilar:

```powershell
npm install --prefix .tools/browser --no-audit --no-fund playwright@1.65.2
node test/web/fluxo-itsm.cjs
```

Playwright é uma ferramenta opcional de teste e não uma dependência da aplicação. O cenário cobre os três perfis, celular (390 px), artigos e texto com acentos/HTML literal, categorias e SLA, gestão de usuários, filtros, prioridade, notas internas, fluxo de abertura a fechamento com artigo, indicadores, Swagger e logout. Capturas de tela e log do servidor de teste ficam em `.tools/etapa4-*.png` e `.tools/navegador-etapa4-servidor.log`.

## Finalização Enterprise — produto, arquitetura e operação

### Novos diferenciais

| Recurso | Contrato e limites |
| --- | --- |
| Busca global | `GET /api/busca?texto=...`: uma consulta SQL com `UNION ALL`, projeção enxuta e até 12 resultados de chamados/artigos. Busca protocolo, título e nome do solicitante; protocolo exato tem precedência. Mínimo 2 e máximo 160 caracteres; `%`/`_` são literais. Solicitantes só encontram seus chamados, e artigos precisam estar publicados. |
| Sugestões de solução | `GET /api/artigos/sugestoes?categoriaId=1&texto=...`: até 3 artigos publicados, priorizando a categoria e até cinco palavras relevantes. Disponível no formulário de abertura e nos detalhes. É uma busca determinística local, sem IA externa ou envio de descrições a terceiros. |
| Relatório Excel | `GET /api/chamados/exportar`: mesmos filtros/escopo da listagem, CSV com BOM UTF-8, separador `;`, aspas escapadas e proteção contra fórmulas. Não inclui senhas, tokens, histórico ou notas internas. Limite explícito de 10.000 chamados; acima disso pede filtros mais restritos. |
| Dashboard executivo | `GET /api/dashboard/executivo`: `inicio`, `fim`, `categoriaId`, `tecnicoId` e `todos`. Acrescenta evolução, SLA de resolução por prioridade/categoria, quantidade próxima do vencimento e variação de volume em relação ao período anterior de mesma duração. Exclusivo de ADMIN. O contrato `/api/dashboard` continua disponível para o console e integrações anteriores. |
| Prontidão | `GET /health`: `UP` apenas após o término da inicialização, incluindo bootstrap do administrador. Durante inicialização responde 503. Não revela dados de configuração nem credenciais. |

O resumo de indicadores considera a coorte de **abertura** no período, conforme o contrato anterior. O gráfico temporal conta aberturas e resoluções **ocorridas no período**, incluindo resoluções de chamados abertos antes dele. Não são, portanto, denominadores equivalentes. Dados são agrupados por dia, mês (mais de 90 dias) ou ano (mais de cinco anos), sem gerar séries diárias ilimitadas. `Todos` começa na primeira abertura cadastrada e não calcula variação. Quando a base anterior é zero e o volume atual é positivo, a variação fica ausente, evitando percentual inventado. SLA por grupo mostra somente resoluções avaliadas, e as tabelas informam seus denominadores. Meta visual dos gráficos: 100%, não uma garantia de cumprimento.

### Interface e design system

- Menu lateral colapsável, topbar, identificação por iniciais e busca por `Ctrl+K`/`Cmd+K`, navegável por Tab/Enter/Escape.
- Temas claro/escuro com tokens CSS em `ui/workspace.css`, preferência em `localStorage` **somente para o tema**. JWT continua exclusivamente em memória.
- Notificações dispensáveis com regiões acessíveis, skeletons, estados vazios com ação e redução de animações conforme preferência do sistema.
- Tabela operacional com detalhes e Kanban por status para a equipe. O Kanban representa **a página filtrada atual**, não toda a fila; não há arraste que contorne as transições do domínio.
- Dashboard com Hoje/7 dias/30 dias/Todos, período manual, categoria e técnico; gráficos de rosca, evolução e SLA por grupo. A rosca permite filtrar a listagem pelo status selecionado.
- Chart.js **4.4.8**, versão fixa e SRI, carregado de CDN com fallback local em 2,5 segundos. A cópia local e sua licença permitem demonstração offline. Os mesmos dados ficam disponíveis em tabelas HTML acessíveis se os gráficos falharem. CSP permite scripts locais e `cdn.jsdelivr.net`; não permite scripts inline da aplicação.
- Código novo em módulos ES6 (`ui/theme.js`, `ui/charts.js`, `ui/workspace.js`), ligado ao núcleo operacional por um adaptador explícito e eventos; sem transpiler ou bundler.

### Auditoria técnica

Foram preservadas as regras puras de domínio e as autorizações nos serviços. A leitura paginada de chamados utiliza um grafo de entidades para carregar solicitante/técnico/categoria sem uma consulta adicional por linha. A busca e os filtros usam parâmetros, com escopo antes do limite. As exportações são autenticadas e marcadas `no-store`. Erros MVC e de segurança permanecem em `ProblemDetail` (RFC 9457); falhas inesperadas registram tipo e correlação, sem despejar mensagens SQL/valores sensíveis nos logs. O modo debug herdado do ambiente é desativado pelos scripts de execução.

As migrations V1/V2/V3 aplicadas **não foram reescritas**. Os seeds usam IDs gerados pelo próprio banco; assim as sequences de identidade avançam naturalmente, sem necessidade de `setval` adicional. A sequência de chamados é independente e avançada explicitamente somente na importação legada. Novas categorias/usuários após o seed foram exercitados no PostgreSQL real. A tabela reservada `sequencia_protocolo` continua sem uso; o protocolo usa a sequência global de ID, como documentado anteriormente.

```mermaid
erDiagram
    USUARIO ||--o{ CHAMADO : solicita
    USUARIO o|--o{ CHAMADO : atende
    CATEGORIA ||--o{ CHAMADO : classifica
    CATEGORIA ||--o{ REGRA_SLA : configura
    CATEGORIA ||--o{ ARTIGO : organiza
    USUARIO ||--o{ ARTIGO : escreve
    ARTIGO o|--o{ CHAMADO : fundamenta_solucao
    CHAMADO ||--o{ HISTORICO : registra
    USUARIO ||--o{ HISTORICO : autor
```

### PostgreSQL 16 real

O `docker-compose.yml` sobe PostgreSQL 16 com healthcheck, checksum de dados, volume persistente e porta exposta somente em loopback. Não há senha fixa no arquivo. Preparação:

```powershell
Copy-Item .env.example .env
# Edite .env: DB_PASSWORD, JWT_SECRET_BASE64 e BOOTSTRAP_ADMIN_PASSWORD são obrigatórios.
# Gere uma chave aleatória de 32 bytes em Base64:
$chaveChamado = New-Object byte[] 32
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($chaveChamado)
[Convert]::ToBase64String($chaveChamado)
docker compose --env-file .env up -d --wait
powershell -NoProfile -ExecutionPolicy Bypass -File .\executar.ps1 -Perfil prod
```

O script lê `.env` como pares literais e não o executa como código; variáveis de ambiente já existentes têm precedência. O perfil `prod` usa defaults somente para URL/usuário locais, exigindo senha/chave/credenciais próprias. O bootstrap cadastra o administrador apenas se não existe um ativo e nunca redefine uma conta existente.

A homologação executada utilizou **PostgreSQL 16.16**, banco separado `chamadoti_homolog`, porta local 25432 e credenciais aleatórias em `.tools/homolog.env` (ignorado no versionamento). Validou migrations limpas, Hibernate `validate`, reinicialização sem reaplicar migrations, usuários e sequences, três perfis, isolamento, fluxo até fechamento, SLA, artigos, notas internas, busca, relatório, dashboard filtrado e revogação. O H2 pessoal não foi usado no teste. Também foi validado um `pg_dump` seguido de `pg_restore` em outro banco vazio, conferindo contagens e histórico do Flyway.

Para repetir automaticamente: `powershell -File ops/homologar-postgres.ps1` prepara o ambiente isolado e para o container ao terminar, preservando o volume. O cenário HTTP reproduzível é `node test/postgres/homologar.cjs`, após compilar e iniciar o Compose com `--project-name chamadoti-homolog --env-file .tools/homolog.env`. Esse arquivo privado precisa conter `DB_NAME`, `DB_PORT`, `DB_USER` e `DB_PASSWORD`. O teste guarda a senha de bootstrap uma vez e cria novos operadores de homologação em cada execução; use apenas banco dedicado a testes. Pare o container ao concluir com `docker compose --project-name chamadoti-homolog --env-file .tools/homolog.env stop` (sem remover volumes).

### Pacote portátil e apresentação

```powershell
# Compila, executa todos os testes e gera a distribuição:
powershell -NoProfile -ExecutionPolicy Bypass -File .\executar.ps1 -Empacotar
```

O resultado é `dist/ChamadoTI/` e `dist/ChamadoTI-Windows.zip`, com JAR, runtime Java reduzido para Windows, iniciadores Windows/Linux, `.env.example`, Compose, backup e manual. **Não são copiados banco pessoal, .env preenchido, chaves JWT, logs ou contas extras.** A primeira execução cria uma base demonstrativa limpa. Cada empacotamento usa uma montagem nova; uma pasta `dist/ChamadoTI` já existente é preservada em `dist/ChamadoTI-anterior-<id>`, incluindo eventuais dados criados pelo usuário. Esses dados nunca entram no ZIP novo. Extraia o ZIP em uma pasta com permissão de escrita e execute `iniciar.cmd`; acesse `http://127.0.0.1:8080`. Mantenha o terminal aberto e use Ctrl+C para encerrar.

O runtime incluído é específico de Windows e da arquitetura do JDK de geração. Em Linux, execute `bash iniciar.sh` com Java 21 instalado ou um runtime Linux compatível em `runtime/`. Não é um instalador MSI e não depende de Maven/Docker para a demonstração H2.

Na árvore de fontes, `-Perfil dev` usa H2; `-Perfil local` é um alias mantido. `-Perfil prod` usa PostgreSQL; `-Console` conserva o modo terminal. No pacote, use `iniciar.cmd -Perfil prod` ou `iniciar.cmd -Console`; `-Porta 8081` seleciona outra porta no Windows. Em Linux, `SPRING_PROFILES_ACTIVE=prod bash iniciar.sh` ou argumentos Spring após o script.

### Backup e restauração

- H2: encerre o servidor e execute `powershell -File ops/backup.ps1 -Perfil dev` (no pacote: `backup.ps1`). O script abre o arquivo exclusivamente e recusa cópia se ele estiver em uso. Guarde o backup fora da máquina; para restaurar, com o servidor parado, preserve a base atual e copie o `.mv.db` para `dados/chamadoti_db.mv.db`.
- PostgreSQL do Compose: com `.env` configurado, `powershell -File ops/backup.ps1 -Perfil prod` produz um dump custom em `backups/`. A cópia binária usa `docker compose cp`, sem redirecionamento textual do PowerShell. A restauração deve ser validada em **outro banco vazio**, usando `createdb` e `pg_restore --exit-on-error --no-owner --dbname=<banco_novo> <backup.dump>`. Confira as tabelas/migrations e só depois altere `DB_URL`; preserve o banco anterior para retorno.
- O esquema Flyway faz parte do backup. Não apague seu histórico, não altere checksums e não use `clean` em uma base com dados reais. Tokens antigos podem ser invalidados ao trocar a chave JWT; usuários/senhas permanecem na base restaurada.

### Evidências e limites da entrega

#### Renovar cenários de demonstração sob demanda

Inicie com `./executar.ps1 -Perfil demo` (ou `-Perfil showcase`, alias de `demo`). O endpoint `POST /api/admin/demo/renovar-cenarios` só é registrado com `demo` ativo e `prod` ausente. Exige autenticação de administrador também no serviço; técnico/solicitante recebem 403. Não há renovação automática ao iniciar.

Com um token de administrador obtido pelo login normal, execute em outro terminal:

```powershell
Invoke-RestMethod -Method Post `
  -Uri 'http://127.0.0.1:8080/api/admin/demo/renovar-cenarios' `
  -Headers @{ Authorization = "Bearer $tokenDemo" }
```

A resposta informa `referencia`, `renovados` e `ignorados`. Atualize a fila/dashboard após a operação. Na base demonstrativa íntegra, 24 chamados são renovados, recuperando dois críticos entre 80% e 100% do SLA e um violado, em relação ao `Clock` atual. Repetir no mesmo instante não acumula deslocamentos.

A migration **nova e aditiva V7**, exclusiva das locations de showcase, cria `demo_cenario` para registrar a procedência dos seeds V4/V5 pelas assinaturas de abertura do histórico e pelo solicitante demonstrativo. Não altera V1–V6, não apaga dados e não renova datas por conta própria. Não identifica cenários apenas por título ou faixa de IDs. Em bases já usadas, registros modificados ou com interações posteriores à carga são preservados e podem não ser registrados.

A renovação desloca abertura, primeira resposta, metas, resolução, fechamento, cancelamento e eventos do histórico pelo mesmo intervalo. Preserva durações, MTTR/FRT, estados, prioridades, soluções, artigos e protocolos (incluindo o ano original do identificador). Usa transação e locks; cenários editados ou com novos eventos após o registro são ignorados, assim como chamados manuais, mesmo com títulos iguais. Portanto, a operação não restaura estados alterados durante a apresentação e não promete os três alertas originais quando esses cenários já foram operados.

Validação: `mvn package` aprovado com **64 testes**, sem falhas, erros ou ignorados. Os novos testes cobrem relógio avançado em 90 dias, repetição, preservação de MTTR/FRT e de registros manuais/editados, autorização, ausência dos componentes em produção e aplicação da V7 em base V1–V6 existente com checksums anteriores preservados. Evidência: `demo-renovacao-package.log`.

#### Consulta enxuta de autenticação JWT

O repositório usa `UsuarioAutenticacaoView` com seleção explícita de apenas `id`, `email`, `perfil`, `ativo` e `versaoAutenticacao`. `TokenConverter`, `IdentidadeAtual.valida()` e verificações de ID/perfil consultam essa projeção, sem carregar `foto` ou `senha_hash`. Ativação, perfil e versão continuam sendo conferidos no banco, sem cache que atrase a revogação. `JwtConfig` mantém a validação criptográfica, de emissor, audiência e expiração.

`IdentidadeAtual.usuario()` permanece reservado aos casos que precisam da entidade completa, como dados da conta e alterações persistentes. Consultas de negócio que retornam usuários/fotos continuam independentes da validação JWT. Há teste de integração com inspeção do SQL de uma requisição Bearer, exigindo exatamente os cinco campos na leitura de autenticação, além de testes do conversor para perfil, versão revogada, conta inativa e inexistente.

Validação desta refatoração: `mvn package` aprovado com **58 testes**, sem falhas, erros ou ignorados, incluindo os 13 testes de `SecurityTest`, os testes de configuração de segurança e a regressão de fotos. Evidência: `jwt-projecao-package.log`.

#### Contrato unificado das métricas

`MetricasAtendimento` centraliza a classificação de metas, médias temporais e criticidade. `IndicadoresService` é a fonte de consulta e agregação para `/api/indicadores` e para os adaptadores depreciados `/api/dashboard` e `/api/dashboard/executivo` (também sinalizados no OpenAPI). Os endpoints legados mantêm os campos anteriores e acrescentam SLA global, FRT e metodologia; seus valores agora seguem o contrato atual.

- **SLA global:** `100 × cumpridas / (cumpridas + violadas)`, somando metas de primeira resposta pública e resolução dos chamados abertos no intervalo. Metas futuras pendentes, inclusive em risco, ficam fora do denominador. Sem metas avaliadas, retorna `null`.
- **Gráfico por prioridade:** usa as mesmas duas metas, com `noPrazo` significando metas efetivamente cumpridas. `avaliados` e `percentual` vêm do backend. Pendentes sem risco e em risco são séries separadas, sem entrar no percentual; risco é subconjunto de pendentes. A unidade mudou de chamados de resolução para metas de resposta + resolução.
- **MTTR:** média abertura → resolução, selecionada pela data de resolução no intervalo `[início, fim)`, mesmo se a abertura for anterior.
- **FRT:** média abertura → primeiro início de atendimento registrado no histórico, selecionada pela data desse evento; não equivale à primeira resposta pública.
- **Críticos:** chamados ativos com prioridade ALTA ou CRITICA. Cancelados não participam de SLA ou tempos. Encerrados sem data da meta não recebem cumprimento ou violação inferidos.
- **Recortes específicos:** SLA mensal e ranking de técnicos continuam explicitamente identificados como SLA de resoluções concluídas, e não como SLA global. Metodologia e contagens de metas por prioridade acompanham o CSV executivo.
- **Compatibilidade:** o período padrão dos legados passa a ser o mesmo `30D` da API atual; `todos=true` consulta `TODOS`. As séries legadas seguem os limites da fonte única: até 30 dias ou 12 meses. `resolucoesAvaliadas` no resumo legado agora inclui resoluções vencidas ainda abertas; `resolvidosComData` representa a amostra efetivamente resolvida usada pelo MTTR.

Os testes de domínio verificam os limites de prazo, pendentes, cancelamento e seleção temporal. Testes HTTP comparam os três endpoints, verificam a soma das metas por prioridade e preservam ausência de amostra. O teste de navegador compara gráfico e CSV com os valores da API.

Validação da unificação: `mvn package` aprovado com **54 testes**, sem falhas, erros ou ignorados; `node test/web/graficos.cjs` e `node test/web/enterprise.cjs` aprovados, incluindo CSV, fallback offline, temas e regressão do fluxo de atendimento. Evidências em `metricas-package.log`, `metricas-graficos.log` e `metricas-enterprise.log`.

A suíte Java possui **48 testes**, aprovados em `mvn clean package`, incluindo cadastro, validação, preservação e remoção de fotos. O teste `node test/web/fotos.cjs` também passou: upload, preview, troca, remoção, ranking e celular. A homologação anterior em PostgreSQL real aprovou as migrations V1–V5, os 24 chamados da base demonstrativa limpa, as projeções de primeira resposta, os períodos, SLA, séries e ranking, em banco descartável isolado. A V6 foi validada nesta entrega em H2 com modo PostgreSQL. O teste `node test/web/indicadores.cjs` também passou na entrega do dashboard, cobrindo filtros, respostas concorrentes, carregamento, séries diária/mensal, ranking, CSV UTF-8, atalhos dos gráficos, temas, celular, logout e fallback offline. Capturas: `.tools/indicadores-light.png`, `.tools/indicadores-dark.png` e `.tools/indicadores-mobile.png`.

O teste `test/web/fluxo-itsm.cjs` aponta para a regressão Enterprise, aprovada novamente com `node test/web/enterprise.cjs`, cobrindo três perfis, temas, layout móvel, tabela/Kanban, busca global, sugestões, exportação, fluxo completo, histórico interno, configurações, gráficos com CDN bloqueada (fallback offline), Swagger e logout. Capturas: `.tools/enterprise-dark.png`, `.tools/enterprise-light.png` e `.tools/enterprise-mobile.png`.

A homologação funcional não substitui testes de carga, auditoria independente ou configuração de infraestrutura. Para exposição externa, configure proxy HTTPS, políticas de acesso, rotação dos segredos e backups monitorados. A aplicação continua ouvindo somente `127.0.0.1` por padrão; não houve publicação externa nesta entrega.
