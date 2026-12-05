# NVS - Nexo Varejo Suporte

Sistema de suporte técnico para centralizar chamados, histórico de atendimentos, incidentes e indicadores da operação da Nexo Varejo.

## Acesso rápido (deploy)

| O quê | Link |
| --- | --- |
| Frontend (Vercel) | https://nvs-frontend.vercel.app |
| Backend / API (Render) | https://nvs-backend-6vgf.onrender.com |
| Saúde da API | https://nvs-backend-6vgf.onrender.com/health |
| Repositório | https://github.com/emanoelhenrick/nvs-residencia |

> **Atenção:** o backend roda no plano gratuito do Render, que "dorme" após cerca de 15 minutos sem requisições. O primeiro acesso depois disso pode levar de 1 a 2 minutos para responder. Antes de uma apresentação, abra o link de **Saúde da API** alguns minutos antes para acordar o serviço.

## Sumário

- [Integrantes](#integrantes)
- [Stack escolhida](#stack-escolhida)
- [Pré-requisitos](#pré-requisitos)
- [Configuração do ambiente](#configuração-do-ambiente)
- [Execução local](#execução-local)
- [Usuários de demonstração](#usuários-de-demonstração)
- [Testes e builds](#testes-e-builds)
- [Estrutura do repositório](#estrutura-do-repositório)
- [Convenções de desenvolvimento](#convenções-de-desenvolvimento)
- [Estado atual](#estado-atual)

## Integrantes

<table width="100%">
  <tr>
    <td align="center" width="33%">
      <a href="https://github.com/emanoelhenrick">
        <img src="https://github.com/emanoelhenrick.png" width="90px" style="border-radius:50%;" alt="Emanoel Henrick"/><br />
        <b>Emanoel Henrick</b>
      </a>
      <br />
      <small>Tech Lead / Arquitetura</small>
    </td>
    <td align="center" width="33%">
      <a href="https://github.com/jenniferzeferino">
        <img src="https://github.com/jenniferzeferino.png" width="90px" style="border-radius:50%;" alt="Jennifer Zeferino"/><br />
        <b>Jennifer Zeferino</b>
      </a>
      <br />
      <small>Product & Delivery Lead</small>
    </td>
    <td align="center" width="33%">
      <a href="https://github.com/RaieleLeite">
        <img src="https://github.com/RaieleLeite.png" width="90px" style="border-radius:50%;" alt="Raiele Leite"/><br />
        <b>Raiele Leite</b>
      </a>
      <br />
      <small>Frontend e Integração</small>
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <a href="https://github.com/alancodex">
        <img src="https://github.com/alancodex.png" width="90px" style="border-radius:50%;" alt="Alan Vitor"/><br />
        <b>Alan Vitor</b>
      </a>
      <br />
      <small>QA, DevOps e Qualidade</small>
    </td>
    <td align="center" width="33%">
      <a href="https://github.com/Lucas-Viniicius">
        <img src="https://github.com/Lucas-Viniicius.png" width="90px" style="border-radius:50%;" alt="Lucas Vinicius"/><br />
        <b>Lucas Vinicius</b>
      </a>
      <br />
      <small>Full-stack / Apoio Técnico</small>
    </td>
    <td align="center" width="33%">
      <a href="https://github.com/Samara020">
        <img src="https://github.com/Samara020.png" width="90px" style="border-radius:50%;" alt="Samara Mendonça"/><br />
        <b>Samara Mendonça</b>
      </a>
      <br />
      <small>UX/UI e Requisitos</small>
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <a href="https://github.com/RayssaRR">
        <img src="https://github.com/RayssaRR.png" width="90px" style="border-radius:50%;" alt="Rayssa Santana"/><br />
        <b>Rayssa Santana</b>
      </a>
      <br />
      <small>Backend e Banco de Dados</small>
    </td>
    <td align="center" width="33%"></td>
    <td align="center" width="33%"></td>
  </tr>
</table>

## Stack escolhida

| Camada | Tecnologia | Versão inicial |
| --- | --- | --- |
| Frontend | Angular | 20.3.x |
| Linguagem frontend | TypeScript | 5.9.x |
| Runtime frontend | Node.js | 22.x |
| Backend | Java + Spring Boot | Java 21 / Spring Boot 4.1.1 |
| Build backend | Gradle Wrapper | 9.7.1 |
| Banco de dados | PostgreSQL | 16 |
| Migrations | Flyway | Executadas automaticamente na subida do backend |
| Autenticação | JWT, stateless | Implementada (login, cadastro e redefinição de senha) |
| Testes | JUnit/Spring Test e Jasmine/Karma | Conforme os projetos |
| Publicação | Vercel (frontend); Render (backend em Docker e PostgreSQL) | Em produção |

### Justificativa

Angular e Spring Boot foram escolhidos porque são tecnologias já conhecidas pela equipe, reduzem o tempo de entrada e oferecem padrões maduros para manutenção. PostgreSQL atende ao histórico transacional e à correlação de incidentes com consistência ACID. JWT permite autenticação stateless e escala horizontal, mas exige proteção do segredo, expiração e rotação de tokens. A principal atenção inicial é manter Java, Spring Boot, Node e Angular em versões compatíveis e evitar que segredos sejam versionados.


## Pré-requisitos

- Git.
- Docker Engine e Docker Compose.
- Java 21 para executar o backend fora do container.
- Node.js 22 e npm para executar o frontend fora do container.
- Acesso à internet na primeira execução para baixar dependências e imagens.

## Configuração do ambiente

1. Clone o repositório e entre na pasta:

   ```bash
   git clone https://github.com/emanoelhenrick/nvs-residencia.git
   cd nvs-residencia
   ```

2. Crie o arquivo local de ambiente:

   ```bash
   cp .env.example .env
   ```

   No Windows (PowerShell), use `Copy-Item .env.example .env`.

3. Altere `POSTGRES_PASSWORD` e `JWT_SECRET` no `.env`. O arquivo `.env` é ignorado pelo Git e nunca deve conter valores reais em commits.

### Variáveis de ambiente

| Variável | Uso | Exemplo seguro de desenvolvimento |
| --- | --- | --- |
| `POSTGRES_USER` | Usuário do PostgreSQL | `docker` |
| `POSTGRES_PASSWORD` | Senha local do PostgreSQL | `change-me` |
| `POSTGRES_DB` | Nome do banco | `nvs-db` |
| `POSTGRES_PORT` | Porta local do PostgreSQL | `5432` |
| `SPRING_DATASOURCE_URL` | URL JDBC usada pelo backend | `jdbc:postgresql://nvs-db:5432/nvs-db` |
| `SPRING_DATASOURCE_USERNAME` | Usuário JDBC | `docker` |
| `SPRING_DATASOURCE_PASSWORD` | Senha JDBC | `change-me` |
| `JWT_SECRET` | Segredo para assinatura de tokens | `replace-with-a-long-random-value` |
| `SERVER_PORT` | Porta HTTP do backend | `8080` |
| `SLA_TIME_ZONE` | Fuso horário usado na cobertura do SLA | `America/Recife` |
| `SLA_HOLIDAYS` | Datas sem cobertura, separadas por vírgula (`AAAA-MM-DD`) | `2026-12-25,2027-01-01` |
| `NVS_AUTH_RESET_URL` | URL da tela de redefinição de senha usada no link gerado | `http://localhost:4200/reset-password` |

### Prazos de SLA dos chamados

O chamado registra automaticamente a abertura. A prioridade nunca é escolhida diretamente:
ela sai da matriz severidade (S1–S4) × urgência (alta/média/baixa), editável em
`/api/v1/config/priority-matrix`. A triagem (`POST /tickets/{id}/triage`) aceita o campo
opcional `urgencyLevel`; sem ele a matriz usa urgência média. Para reavaliar depois, use
`PUT /api/v1/tickets/{id}/priority` com `{"severity":"S2","urgency":"alta","justification":"..."}`.
Os prazos abaixo são os valores iniciais e podem ser alterados em `/api/v1/config/sla-policies`
(a janela de cobertura continua fixa no código). Os tempos consumidos contam apenas dentro
da cobertura aplicável:

| Prioridade | TMR | TMS | Cobertura |
| --- | ---: | ---: | --- |
| P1 — Crítico | 15 min | 2 h | 24/7 |
| P2 — Alto | 30 min | 6 h | Segunda a sábado, 8h–18h |
| P3 — Médio | 2 h | 24 h | Segunda a sábado, 8h–18h |
| P4 — Baixo | 4 h | 72 h | Segunda a sexta, 8h–18h |

Cadastre as datas de feriados nacionais, estaduais e locais em `SLA_HOLIDAYS`; nesses
dias, P2, P3 e P4 não consomem prazo. P1 continua contando 24/7. A primeira resposta é
registrada quando a triagem classifica e atribui o chamado. A resolução é registrada por
`POST /api/v1/tickets/{id}/resolve`. Ambos os horários aparecem no chamado e os eventos
ficam no histórico.

### Endpoints do backend (todos sob `/api/v1`)

| Área | Endpoints |
| --- | --- |
| Sessão | `POST /auth/login`, `POST /auth/register`, `POST /auth/forgot-password`, `POST /auth/reset-password`, `GET /me` |
| Cadastros | `GET /units` (`GET /stores`), `GET /categories`, `GET /teams`, `/users` |
| Chamados | `GET/POST /tickets`, `GET /tickets/{id}`, `GET /tickets/{id}/history` |
| Triagem | `GET /triage/queue`, `POST /tickets/{id}/start-triage`, `POST /tickets/{id}/triage`, `PUT /tickets/{id}/priority` |
| Surtos | `GET /tickets/{id}/outbreak-suggestion`, `POST /tickets/{id}/children`, `POST /incidents/link`, `POST /incidents/discard` |
| Ciclo de vida | `wait`, `resume`, `send-info`, `resolve`, `close`, `cancel`, `reopen`, `continue`, `reassess`, `escalate`, `comments`, `evidences` (todos `POST /tickets/{id}/...`) |
| Configuração | `GET/PUT /config/priority-matrix`, `/config/sla-policies`, `/config/outbreak` (leitura: equipe; alteração: líder) |
| Indicadores | `GET /metrics/sla?priority=&team=&from=&to=`, `GET /sla/report`, `GET /sla/violations` |
| Outros | `GET /notifications`, `GET /access-logs`, `GET /health` |

A documentação interativa (Swagger UI) fica em `/swagger-ui.html` e a especificação OpenAPI em `/v3/api-docs`.

Regras que o backend aplica:

- **Cancelamento** só em chamados Abertos ou Em triagem.
- **Fechamento** (`POST /tickets/{id}/close`): o solicitante confirma a resolução ou a equipe encerra. Com SLA violado, a violação é registrada e a equipe precisa justificar (RN12). Sem manifestação em 48h, o job fecha sozinho.
- **Escalonamento** com `assigneeId` (ou só `teamId`) troca de fato o responsável/equipe; só com `text` apenas registra a revisão.
- **Surto**: 3 chamados da mesma categoria e unidade em até 15 min (configurável). Ao atingir o mínimo, a triagem recebe uma notificação; o vínculo continua exigindo confirmação.
- **Esqueci a senha**: gera um link de uso único válido por 30 min. Ainda não há envio de e-mail: o link é escrito no log do backend. Configure a URL da tela em `NVS_AUTH_RESET_URL` (padrão `http://localhost:4200/reset-password`).

## Execução local

### Com Docker Compose

Suba banco, backend e frontend:

```bash
docker compose up --build
```

Acesse:

- Frontend: http://localhost:4200
- Backend: http://localhost:8080
- Saúde da API: http://localhost:8080/health
- Swagger: http://localhost:8080/swagger-ui.html
- PostgreSQL: `localhost:5432`

Para parar os serviços:

```bash
docker compose down
```

Para parar e também apagar os dados do banco local:

```bash
docker compose down -v
```

### Sem container para as aplicações

Suba apenas o banco:

```bash
docker compose up -d nvs-db
```

Em um terminal, execute o backend:

```bash
cd backend
./gradlew bootRun
```

No Windows (PowerShell), use `.\gradlew bootRun`. O comando fica "executando" enquanto o servidor estiver no ar; isso é o esperado. Para parar, use `Ctrl + C`.

Em outro terminal, instale e execute o frontend:

```bash
cd frontend
npm ci
npm start
```

## Testes e builds

Backend:

```bash
cd backend
./gradlew test
./gradlew build
```

Frontend:

```bash
cd frontend
npm ci
npm test -- --watch=false --browsers=ChromeHeadless
npm run build
```

O endpoint `GET /health` retorna `{ "status": "ONLINE" }` sem autenticação para permitir monitoramento básico. Os demais endpoints devem exigir autenticação quando forem implementados.

## Usuários de demonstração

As migrations do banco (Flyway) já criam usuários de exemplo, então o sistema pode ser testado logo após subir, tanto localmente quanto no deploy. **A senha de todos é `demo@nexo123`.**

| Perfil | Nome | E-mail | O que dá para testar |
| --- | --- | --- | --- |
| Solicitante | Ana Silva | `ana.silva@nexovarejo.com.br` | Abrir e acompanhar chamados |
| Solicitante | Bruno Rocha | `bruno.rocha@nexovarejo.com.br` | Abrir e acompanhar chamados |
| Triagem | Marina Costa | `marina.costa@nexovarejo.com.br` | Fila de triagem, prioridade e atribuição |
| Especialista | Rafael Melo | `rafael.melo@nexovarejo.com.br` | Atendimento de chamados (Sistemas N2) |
| Especialista | João Santos | `joao.santos@nexovarejo.com.br` | Atendimento de chamados (Infraestrutura) |
| Fornecedor | Carlos Nunes | `carlos@tecprint.com.br` | Atendimento como fornecedor externo (TecPrint) |
| Líder | Paulo Lima | `paulo.lima@nexovarejo.com.br` | Acesso completo, incluindo a Administração |

Para um primeiro teste, entre com o **Paulo Lima** (líder), que enxerga todas as telas. Depois, para ver o fluxo completo de um chamado, abra um chamado com a **Ana Silva**, faça a triagem com a **Marina Costa** e atenda com o **Rafael Melo**.

## Estrutura do repositório

A estrutura abaixo representa uma organização futura para o desenvolvimento. Ela ainda será construída conforme os módulos do sistema forem implementados.

```text
backend/src/
├── main/
│   ├── java/com/nvs/ams/
│   │   ├── AmsApplication.java
│   │   ├── config/
│   │   │   ├── SecurityConfig.java
│   │   │   └── OpenApiConfig.java
│   │   ├── shared/
│   │   │   ├── validation/
│   │   │   └── util/
│   │   ├── domain/
│   │   │   ├── model/
│   │   │   │   ├── ticket/
│   │   │   │   ├── incident/
│   │   │   │   └── user/
│   │   │   ├── exception/
│   │   │   └── service/
│   │   ├── application/
│   │   │   ├── dto/
│   │   │   └── service/
│   │   ├── presentation/
│   │   │   └── controller/
│   │   └── infra/
│   │       └── repository/
│   └── resources/
│       ├── application.properties
│       └── db/migration/
└── test/
   └── java/com/nvs/ams/
      ├── domain/
      ├── application/
      ├── presentation/
      └── infra/

frontend/src/
├── main.ts
├── index.html
├── styles.scss
└── app/
   ├── core/
   │   ├── guards/
   │   ├── interceptors/
   │   ├── services/
   │   └── models/
   ├── shared/
   │   ├── components/
   │   ├── directives/
   │   ├── pipes/
   │   └── models/
   ├── layout/
   │   ├── components/
   │   └── layout.routes.ts
   ├── features/
   │   ├── auth/
   │   │   ├── pages/
   │   │   ├── components/
   │   │   ├── services/
   │   │   └── models/
   │   ├── tickets/
   │   │   ├── pages/
   │   │   ├── components/
   │   │   ├── services/
   │   │   └── models/
   │   ├── incidents/
   │   └── dashboard/
   ├── app.config.ts
   ├── app.routes.ts
   └── app.spec.ts
```

## Convenções de desenvolvimento

### Branches

- `main`: produção.
- `develop`: integração.
- `feature/nome-da-tarefa`: novas funcionalidades.
- `fix/nome-do-bug`: correções.
- `hotfix/nome`: correções urgentes em produção.

### Commits

Usamos [Conventional Commits](https://www.conventionalcommits.org/):

- `feat:` nova funcionalidade.
- `fix:` correção de bug.
- `docs:` documentação.
- `refactor:` refatoração sem mudança de comportamento.
- `test:` inclusão ou ajuste de testes.
- `chore:` manutenção e configurações.

Exemplo: `feat: adiciona correlação automática de chamados por unidade`.

## Estado atual

A estrutura executável inclui frontend Angular, backend Spring Boot, PostgreSQL local via Docker Compose, endpoint `/health`, testes e pipeline de build/testes. O backend cobre o fluxo completo do MVP: abertura, triagem com matriz de prioridade, surtos, ciclo de vida com pausa de SLA, fechamento (manual e automático), configuração sem código, indicadores e autenticação JWT.