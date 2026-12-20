# 🎰 Sistema de Cassino Online (créditos fictícios)

> **AV4 – Desenvolvimento de Sistemas em Arquitetura MVC**
> Universidade do Estado da Bahia (UNEB) · Departamento de Ciências Exatas e da Terra, Campus I
> Colegiado de Sistemas de Informação · Semestre 2026.2
> Disciplina: Linguagem de Programação III · Professor: Vagner Fonseca

⚠️ **Aviso:** o sistema trabalha **exclusivamente com créditos fictícios**. Não há integração com meios de pagamento reais.

📋 O andamento do planejamento está em [`TAREFAS.md`](TAREFAS.md).

---

## 🚀 Como rodar o projeto

### Pré-requisitos

- **Java 25 (JDK 25)** instalado e configurado no `PATH` (`JAVA_HOME`)
- **Node.js** e **npm** instalados (para o frontend Angular)

> O Maven é opcional, pois o backend já inclui o Maven Wrapper (`mvnw` / `mvnw.cmd`). O banco de dados utilizado é o **H2 em memória**, populado automaticamente na inicialização (`DadosIniciais`).

### 1. Backend (Spring Boot — porta `8080`)

No diretório `backend/`:

```bash
# Windows (PowerShell ou CMD)
cd backend
.\mvnw.cmd spring-boot:run
```

```bash
# Linux / macOS
cd backend
./mvnw spring-boot:run
```

- API disponível em: `http://localhost:8080/api`
- Console do H2: `http://localhost:8080/h2-console` (JDBC URL: `jdbc:h2:mem:cassinodb`, usuário: `sa`, senha: `12345678`)
- Para rodar os testes do backend: `.\mvnw.cmd test` (ou `./mvnw test`)

### 2. Frontend (Angular — porta `4200`)

Em outro terminal, no diretório `frontend/`:

```bash
cd frontend
npm install   # apenas na primeira execução
npm start
```

- Aplicação disponível em: `http://localhost:4200`
- O script `npm start` já sobe o `ng serve` com o proxy (`proxy.conf.js`) redirecionando `/api` para `http://localhost:8080`.

### 3. Credenciais iniciais para login

| Perfil | Usuário (`username`) | Senha |
|---|---|---|
| Administrador (`ADMIN`) | `admin` | `admin123` |
| Apostador (`USER`) | `maria.silva@email.com` | `aposta123` |
| Apostador (`USER`, saldo `590,00`) | `carlos.souza@email.com` | `aposta123` |

> Coleções de requisições para testes manuais estão disponíveis em [`docs/thunder-client/`](docs/thunder-client/) (Thunder Client) e [`docs/bruno/`](docs/bruno/) (Bruno).

---

## 1. Tema e objetivo

Sistema web de apostas em eventos (esportivos ou similares) com carteira de créditos fictícios, desenvolvido em arquitetura **MVC**, com separação clara entre Model, Controller e View.

A **base conceitual** do projeto é o material da aula *301 – Instalando e Configurando o Angular* (Angular + Spring, prof. Vagner Fonseca), que constrói um CRUD de cursos e aulas. Os padrões dessa aula são reaproveitados aqui (ver seção 6).

## 2. Integrantes

| Nome | Responsabilidade principal |
|---|---|
| Lucas Vinicius | Backend, integração e documentação |
| Victor César | Backend, frontend e integração |
| Raphael Ribeiro | Backend, testes e regras de negócio |
| Rafael da Mata | Frontend, interface e documentação |

## 3. Tecnologias e versões

> Preencher com as versões realmente usadas. A coluna "Base" indica o que a aula 301 utiliza.

| Camada | Tecnologia | Base (aula 301) | Versão usada |
|---|---|---|---|
| Backend | Java (JDK) | JDK 25 | _a definir_ |
| Backend | Maven | Apache Maven | _a definir_ |
| Backend | Spring Boot (Web, Data JPA, **Validation**) | Spring Initializr via VS Code | _a definir_ |
| Backend | Lombok | usado no início e **removido** na refatoração da aula | _decisão do grupo_ |
| Banco | H2 em memória (console em `/h2-console`) | H2; MySQL via Docker é opcional | _a definir_ |
| Frontend | Node.js (via nvm no Linux) e npm | Node (nvm) | _a definir_ |
| Frontend | Angular CLI e Angular | `npm install -g @angular/cli` | _a definir_ |
| Frontend | Angular Material | `ng add @angular/material` | _a definir_ |
| Frontend | RxJS | Observables, `async` pipe | _a definir_ |
| Ferramentas | VS Code + extensões (Angular Extension Pack, Oracle Java, Java + Spring Extension Pack, Spring Boot Extension Pack) | sim | — |
| Testes de API | Thunder Client (extensão do VS Code) | sim | _a definir_ |
| Controle de versão | Git | — | _a definir_ |
| Opcionais | Spring Security (login/sessão), Docker + MySQL | sim | **Spring Security adotado (Fase 4)** |

## 4. Funcionalidades

**Obrigatórias**

- **RF01** – CRUD de apostadores (nome, e-mail, data de nascimento, saldo)
- **RF02** – CRUD de eventos (participantes, modalidade, início, status Aberto/Encerrado/Cancelado)
- **RF03** – Opções de aposta por evento, com odd
- **RF04** – Registrar aposta com retorno potencial (valor × odd) antes de confirmar
- **RF05** – Encerrar evento informando a opção vencedora e liquidar as apostas automaticamente
- **RF06** – Depositar créditos fictícios e exibir o extrato da carteira
- **RF07** – Histórico de apostas (Pendente, Ganha, Perdida, Anulada)

**Desejáveis** (marcar as implementadas)

- [ ] **RF08** – Limite diário de valor apostado (jogo responsável)
- [ ] **RF09** – Aposta múltipla (odd = produto das odds)
- [ ] **RF10** – Ranking de apostadores por lucro no período

## 5. Regras de negócio

| ID | Regra |
|---|---|
| RN01 | Apostador deve ter 18 anos ou mais na data do cadastro |
| RN02 | Aposta só é aceita se saldo ≥ valor; o valor é debitado e gera transação no extrato |
| RN03 | Não aceita aposta em evento que não esteja Aberto ou cujo início já passou |
| RN04 | Liquidação: Ganha credita valor × odd registrada; Perdida não credita; evento Cancelado anula e estorna; aposta não é liquidada duas vezes |
| RN05 | Valor da aposta entre mínimo e máximo (**definir: ex. 1 a 1.000**) e odd sempre > 1,00 |

## 6. Padrões e conceitos adotados (base: aula 301)

| Conceito | Como será usado no Cassino |
|---|---|
| **DTO como `record`** | Entrada e saída da API sem expor entidades JPA, com Bean Validation nos campos do DTO (RNF04) |
| **Mapper (`@Component`)** | Conversão manual `toDTO` / `toEntity`; na atualização, copiar apenas campos editáveis (RNF27) |
| **PageDTO + paginação** | `PageRequest` no service, `@PositiveOrZero page` e `@Positive @Max(100) pageSize` no controller; no front, `mat-paginator` |
| **Enums + `AttributeConverter`** | Status gravados com texto legível ("Aberto", "Ganha") via `@Converter(autoApply = true)` |
| **`@ValueOfEnum`** | Validador próprio para garantir que o texto recebido corresponde a um valor do enum |
| **Relacionamento 1:N** | `@OneToMany(cascade, orphanRemoval, mappedBy)` + `@ManyToOne(fetch = LAZY, optional = false)` |
| **Exclusão lógica** | `@SQLDelete` + `@SQLRestriction` com status Ativo/Inativo, para registros com dependentes (ex.: apostador com apostas) |
| **Exceções** | `RecordNotFoundException` (404), exceção de regra de negócio (409) e `@RestControllerAdvice` tratando também `MethodArgumentNotValidException`, `ConstraintViolationException` e `MethodArgumentTypeMismatchException` |
| **`CommandLineRunner`** | Carga inicial automática (`initDatabase`) |
| **Rotas lazy por funcionalidade** | `loadChildren` + arquivo `*.routes.ts` em cada módulo |
| **Resolver** | `ResolveFn` para carregar o registro em `edit/:id` (funciona ao recarregar a URL) |
| **Componente de página + componente de lista** | Página cuida de dados, diálogos e rotas; lista recebe `input()` e emite `output()` (add, edit, remove) |
| **RxJS** | `async` pipe, `@if/@else`, `catchError`, `BehaviorSubject` + `switchMap` para recarregar após excluir, spinner via `startWith(null)` |
| **Diálogos e feedback** | `ErrorDialog` e `ConfirmationDialog` em `shared`, `MatSnackBar` para sucesso |
| **Reactive Forms** | `NonNullableFormBuilder`, `Validators`, `mat-error`, `mat-hint`, `FormUtilsService` com mensagens de erro |
| **`FormArray`** | Opções de aposta (odds) dentro do formulário de Evento, com adicionar/remover |
| **Proxy do Angular** | `proxy.conf.js` + `npm run start`, API em `api/...` |

**Sugestão de correspondência com o projeto-base** (a confirmar pelo grupo):

| Aula 301 | Cassino |
|---|---|
| `Course` (CRUD principal) | `Evento` (e também `Apostador`) |
| `Lesson` (1:N, `FormArray`) | `OpcaoAposta` (odd), dentro do formulário de Evento |
| `Category` / `Status` (enums) | `StatusEvento`, `StatusAposta`, `TipoTransacao` (`DEPOSITO`, `APOSTA`, `PREMIO`, `ESTORNO`) |
| Status Ativo/Inativo (soft delete) | Apostador inativado |
| `CoursePageDTO` | `EventoPageDTO`, `ApostadorPageDTO` |
| `AppUser` + login com sessão | **Adotado na Fase 4** (`AppUser`, `Role`, sessão HTTP + CSRF) |

## 7. Modelo de dados

**Entidades:** `Apostador`, `AppUser`, `Evento`, `OpcaoAposta`, `Aposta`, `Transacao`

**Relacionamentos:**

- Evento 1:N OpcaoAposta
- Apostador 1:N Aposta
- OpcaoAposta 1:N Aposta
- Apostador 1:N Transacao

> Inserir aqui o diagrama ER/classes (imagem em `docs/`).

## 8. Arquitetura

```
backend/
├── pom.xml
├── compose.yaml                  # opcional (Docker + MySQL)
└── src/main
    ├── java/.../cassino
    │   ├── CassinoApplication.java   # main + CommandLineRunner (carga inicial)
    │   ├── controller/               # recebe a requisição, aciona @Valid e delega ao service
    │   ├── service/                  # toda a regra de negócio (RN01–RN05)
    │   ├── repository/               # Spring Data JPA (somente acesso a dados)
    │   ├── model/                    # entidades JPA
    │   ├── dto/                      # records de entrada/saída e PageDTO
    │   │   └── mapper/               # conversão entidade <-> DTO
    │   ├── enums/                    # enums + converters/ + validation/ (@ValueOfEnum)
    │   ├── exception/                # exceções de domínio + @RestControllerAdvice
    │   └── security/                 # Spring Security (SecurityConfig, AppUserPrincipal, AppUserDetailsService, AutorizacaoService)
    └── resources/application.properties

frontend/
├── proxy.conf.js
└── src/app
    ├── app.ts · app.html · app.routes.ts · app.config.ts
    ├── apostadores/
    │   ├── apostadores/              # página (dados, diálogos, navegação)
    │   ├── apostadores-list/         # lista (input/output)
    │   ├── apostador-form/
    │   ├── model/                    # interfaces
    │   ├── services/                 # HttpClient + URL da API em constante
    │   ├── guards/                   # resolver
    │   └── apostadores.routes.ts
    ├── eventos/                      # idem, com FormArray de opções
    ├── apostas/
    ├── carteira/
    ├── shared/
    │   ├── components/               # error-dialog, confirmation-dialog
    │   ├── pipes/
    │   └── form/                     # form-utils.service.ts
    └── auth/                         # opcional (guard, interceptor, service)
```

## 9. Como executar

### Pré-requisitos

JDK, Maven, Node.js (npm) e Angular CLI (`npm install -g @angular/cli`; conferir com `ng --version`). No Windows, configurar as variáveis `JAVA_HOME` e `M2_HOME` e adicionar `%JAVA_HOME%\bin` e `%M2_HOME%\bin` ao `Path`.

### Backend

```bash
cd backend
mvn clean install
mvn spring-boot:run      # ou executar a classe principal pelo VS Code
```

- URL base: `http://localhost:8080/api`
- Console do H2: `http://localhost:8080/h2-console/` (JDBC URL conforme `application.properties`)

### Frontend

```bash
cd frontend
npm install
npm run start            # sobe o ng serve com --proxy-config proxy.conf.js
```

- URL: `http://localhost:4200`
- O `proxy.conf.js` encaminha `/api` para `http://localhost:8080/`, evitando erro de CORS (RNF16).

## 10. Dados de teste

A carga inicial roda automaticamente ao iniciar a aplicação (`DadosIniciais` / `CommandLineRunner`), preservando registros já existentes e garantindo pelo menos 5 registros por entidade principal já implementada:

- **Eventos (6 registros):** 3 eventos `ABERTO` futuros (`Bahia x Vitória`, `Flamengo x Palmeiras`, `Lakers x Celtics`), 1 evento `ABERTO` já iniciado (`FURIA x MIBR`), 1 evento `ENCERRADO` (`Djokovic x Alcaraz`) e 1 evento `CANCELADO` (`Verstappen x Hamilton`).
- **Opções de Aposta (11 registros):** 3 opções no evento 1 (`Vitória Bahia` 2.10, `Empate` 3.25, `Vitória Vitória` 3.40), 2 no evento 2, 2 no evento 3, 2 no evento 4 e 2 no evento 5 (`ENCERRADO`, permitindo testar bloqueio `409` em `PUT/DELETE /api/opcoes/{id}`).
- **Apostadores (5 registros):** 5 apostadores maiores de idade — incluindo `Lucas Pereira`, que completa 18 anos na data atual (`LocalDate.now().minusYears(18)`) — todos inicializados com `saldo = 0.00` (decisão D1).
- **Usuários de acesso (`AppUser`, Fase 4):** 1 administrador (`admin` / `admin123`, papel `ADMIN`) e 5 apostadores de teste vinculados aos apostadores iniciais (`maria.silva@email.com` até `lucas.pereira@email.com`, senha `aposta123`, papel `USER`), todos persistidos com hash **BCrypt**.

| Usuário (`username`) | Senha | Papel | `apostadorId` |
|---|---|---|---|
| `admin` | `admin123` | `ADMIN` | `null` |
| `maria.silva@email.com` | `aposta123` | `USER` | `1` |
| `joao.santos@email.com` | `aposta123` | `USER` | `2` |
| `ana.oliveira@email.com` | `aposta123` | `USER` | `3` |
| `carlos.souza@email.com` | `aposta123` | `USER` | `4` |
| `lucas.pereira@email.com` | `aposta123` | `USER` | `5` |

| Cenário | Dado | Regra demonstrada |
|---|---|---|
| Cadastro com saldo inicial zerado | Todos os 5 apostadores iniciais com `saldo = 0.00` | Decisão D1 / RNF27 |
| Limite de maioridade (18 anos hoje) | `Lucas Pereira` (`LocalDate.now().minusYears(18)`) | RN01 |
| Evento já encerrado | Evento `5` (`Djokovic x Alcaraz`, `ENCERRADO`) e opções `10`/`11` | RN03 / UC04 / UC05 (`409` em alteração/exclusão) |
| Evento já iniciado | Evento `4` (`FURIA x MIBR`, início há 2 horas) | RN03 (preparo para Fase 6) |
| Evento cancelado | Evento `6` (`Verstappen x Hamilton`, `CANCELADO`) | RN04 (preparo para Fase 7) |
| Menor de 18 anos / odd ≤ 1,00 | Testados via requisições `POST`/`PUT` na coleção Thunder Client | RN01 (`409`) / RN05 (`400`) |
| Apostador com saldo inicial zero | Todos iniciam com `saldo = 0.00`; depósitos e extrato via `CarteiraService` (Fase 5) | RN02 / RF06 (`@Transactional`) |

## 11. Endpoints

### Fase 4 — Autenticação e Segurança (implementado)

A API utiliza **Spring Security** com autenticação baseada em sessão (`JSESSIONID`, tempo limite de **30 minutos**), senhas com hash **BCrypt** e proteção **CSRF para SPA** (`CookieCsrfTokenRepository.withHttpOnlyFalse()` + `CsrfTokenRequestAttributeHandler`), usando o cookie `XSRF-TOKEN` e o header `X-XSRF-TOKEN` em requisições mutáveis (`POST`, `PUT`, `DELETE`).

- **Rotas públicas:** `/api/auth/csrf`, `/api/auth/login`, `/api/auth/me`, `/api/auth/logout` e `/h2-console/**` (quando habilitado).
- **Demais rotas `/api/**`:** exigem sessão autenticada (retornam HTTP `401` em JSON sem redirecionamento para tela de login).
- **Controle de acesso por papel (`@PreAuthorize`):**
  - `GET /api/eventos`, `GET /api/eventos/{id}`, `GET /api/eventos/{eventoId}/opcoes`: qualquer usuário autenticado (`ADMIN` ou `USER`).
  - `POST/PUT/DELETE` em `/api/eventos` e `/api/opcoes`, além de `GET /api/apostadores`, `POST /api/apostadores` e `DELETE /api/apostadores/{id}`: apenas `ADMIN` (`403` para `USER`).
  - `GET /api/apostadores/{id}`, `PUT /api/apostadores/{id}`, `POST /api/apostadores/{id}/depositos` e `GET /api/apostadores/{id}/transacoes`: `ADMIN` ou o próprio apostador autenticado (`403` ao acessar outro apostador).

| Recurso | Método | Endpoint | Descrição | Status de sucesso |
|---|---|---|---|---|
| **Auth** | `GET` | `/api/auth/csrf` | Emite o cookie `XSRF-TOKEN` e retorna o token/header CSRF | `200` |
| **Auth** | `POST` | `/api/auth/login` | Autentica via `application/x-www-form-urlencoded` (`username`, `password`) | `200` (`401` se inválido) |
| **Auth** | `GET` | `/api/auth/me` | Retorna o estado da sessão atual (`autenticado`, `username`, `role`, `apostadorId`) | `200` |
| **Auth** | `POST` | `/api/auth/logout` | Encerra a sessão (`JSESSIONID`) e rotaciona o CSRF | `204` |

### Fases 1–3 e 5 (implementados)

> **Carteira (Fase 5 — UC16, UC09, UC10):** a entidade `Transacao` (`tipo` `TipoTransacao`: `DEPOSITO`, `APOSTA`, `PREMIO`, `ESTORNO`; `valor`, `saldoApos`, `dataHora`, `apostaId` opcional) é persistida pelo `CarteiraService.registrarTransacao(...)` dentro da mesma transação de banco (`@Transactional`) que atualiza `Apostador.saldo` com `@Version`, nunca permitindo saldo negativo (`SaldoInsuficienteException` → `409`).

| Recurso | Método | Endpoint | Descrição | Status de sucesso |
|---|---|---|---|---|
| **Eventos** | `GET` | `/api/eventos?status=&modalidade=&page=0&size=10` | Lista paginada com filtros opcionais | `200` |
| **Eventos** | `GET` | `/api/eventos/{id}` | Busca evento por id | `200` |
| **Eventos** | `POST` | `/api/eventos` | Cria evento com `status = ABERTO` (ignora `status` no corpo) | `201` |
| **Eventos** | `PUT` | `/api/eventos/{id}` | Atualiza evento `ABERTO` (retorna `409` se não estiver aberto) | `200` |
| **Eventos** | `DELETE` | `/api/eventos/{id}` | Exclusão física de evento `ABERTO` (`409` se não estiver aberto) | `204` |
| **Opções de Aposta** | `GET` | `/api/eventos/{eventoId}/opcoes` | Lista opções do evento ordenadas por `id` | `200` |
| **Opções de Aposta** | `POST` | `/api/eventos/{eventoId}/opcoes` | Cria opção em evento `ABERTO` (`odd > 1.00`, descrição única no evento) | `201` |
| **Opções de Aposta** | `PUT` | `/api/opcoes/{id}` | Atualiza opção de evento `ABERTO` (`409` se encerrado/cancelado ou duplicada) | `200` |
| **Opções de Aposta** | `DELETE` | `/api/opcoes/{id}` | Exclui opção de evento `ABERTO` sem apostas vinculadas (`409` caso contrário) | `204` |
| **Apostadores** | `GET` | `/api/apostadores?nome=&page=0&size=10` | Lista paginada com filtro opcional por nome | `200` |
| **Apostadores** | `GET` | `/api/apostadores/{id}` | Busca apostador por id | `200` |
| **Apostadores** | `POST` | `/api/apostadores` | Cadastra apostador (`≥ 18` anos, e-mail único, `saldo = 0.00` pelo sistema) | `201` |
| **Apostadores** | `PUT` | `/api/apostadores/{id}` | Atualiza dados cadastrais (`≥ 18` anos, e-mail único; `saldo` no JSON é ignorado) | `200` |
| **Apostadores** | `DELETE` | `/api/apostadores/{id}` | Exclusão física bloqueada com `409` quando houver dependentes | `204` |
| **Carteira (Fase 5)** | `POST` | `/api/apostadores/{id}/depositos` | Deposita créditos fictícios (`> 0` até `R$ 10.000,00`) e grava `Transacao` (`DEPOSITO`) em `@Transactional` | `201` |
| **Carteira (Fase 5)** | `GET` | `/api/apostadores/{id}/transacoes?tipo=&inicio=&fim=&page=0&size=10` | Extrato paginado decrescente com filtros por `TipoTransacao` e período (`YYYY-MM-DD`) | `200` |

### Fases 6–7 (planejados)

| Método | Endpoint | Descrição | Status de sucesso |
|---|---|---|---|
| `POST` | `/api/apostas` | Registra aposta | `201` |
| `GET` | `/api/apostas` | Histórico de apostas | `200` |
| `POST` | `/api/eventos/{id}/encerramento` | Encerra evento e liquida apostas | `200` |
| `POST` | `/api/eventos/{id}/cancelamento` | Cancela evento e estorna apostas | `200` |

### Formato da lista paginada (`PageDTO`)

```json
{
  "content": [
    {
      "id": 1,
      "nome": "Maria Silva",
      "email": "maria.silva@email.com",
      "dataNascimento": "1998-05-14",
      "saldo": 0.00
    }
  ],
  "totalElements": 5,
  "totalPages": 1
}
```

### Exemplos de JSON (Autenticação, Eventos, Opções de Aposta e Apostadores)

**`GET /api/auth/csrf` (`200 OK`):**

```json
{
  "token": "b6d0d5f1-...",
  "headerName": "X-XSRF-TOKEN",
  "parameterName": "_csrf"
}
```

**`POST /api/auth/login` (`application/x-www-form-urlencoded`: `username=maria.silva@email.com&password=aposta123` + header `X-XSRF-TOKEN`) — resposta `200 OK`:**

```json
{
  "autenticado": true,
  "username": "maria.silva@email.com",
  "role": "USER",
  "apostadorId": 1
}
```

**`GET /api/auth/me` sem sessão (`200 OK`):**

```json
{
  "autenticado": false,
  "username": null,
  "role": null,
  "apostadorId": null
}
```

**`POST /api/eventos` (requisição e resposta `201 Created`):**

```json
{
  "participantes": "Grêmio x Internacional",
  "modalidade": "Futebol",
  "dataHoraInicio": "2027-03-15T19:00:00"
}
```

```json
{
  "id": 7,
  "participantes": "Grêmio x Internacional",
  "modalidade": "Futebol",
  "dataHoraInicio": "2027-03-15T19:00:00",
  "status": "ABERTO"
}
```

**`POST /api/eventos/1/opcoes` (requisição e resposta `201 Created`):**

```json
{
  "descricao": "Ambas marcam",
  "odd": 1.85
}
```

```json
{
  "id": 12,
  "eventoId": 1,
  "descricao": "Ambas marcam",
  "odd": 1.85
}
```

**`POST /api/apostadores` (requisição — `saldo` enviado pelo cliente é ignorado pela RNF27 — e resposta `201 Created` com `saldo = 0.00` pela D1):**

```json
{
  "nome": "Fernanda Lima",
  "email": "fernanda.lima@email.com",
  "dataNascimento": "1997-07-20",
  "saldo": 999999
}
```

```json
{
  "id": 6,
  "nome": "Fernanda Lima",
  "email": "fernanda.lima@email.com",
  "dataNascimento": "1997-07-20",
  "saldo": 0.00
}
```

**`POST /api/apostadores/1/depositos` (requisição e resposta `201 Created` — UC09 / UC16):**

```json
{
  "valor": 500.00
}
```

```json
{
  "id": 1,
  "apostadorId": 1,
  "apostaId": null,
  "tipo": "DEPOSITO",
  "valor": 500.00,
  "saldoApos": 500.00,
  "dataHora": "2026-12-17T05:45:00"
}
```

**`GET /api/apostadores/1/transacoes?tipo=DEPOSITO&inicio=2026-12-01&fim=2026-12-31&page=0&size=10` (`200 OK` — UC10):**

```json
{
  "content": [
    {
      "id": 1,
      "apostadorId": 1,
      "apostaId": null,
      "tipo": "DEPOSITO",
      "valor": 500.00,
      "saldoApos": 500.00,
      "dataHora": "2026-12-17T05:45:00"
    }
  ],
  "totalElements": 1,
  "totalPages": 1
}
```

**Exemplo de erro padronizado (`ErroResposta` — `400`, `401`, `403`, `404` ou `409`):**

```json
{
  "status": 409,
  "mensagem": "O valor máximo por depósito é de R$ 10.000,00",
  "campos": []
}
```

**Erros comuns na Carteira:**
- `400`: valor `<= 0` no depósito (`ErroResposta` com validação de campo) ou período invertido (`inicio > fim`) no extrato.
- `403`: apostador `USER` tentando depositar ou consultar extrato de outro apostador.
- `404`: `apostadorId` inexistente em depósito ou extrato.
- `409`: depósito acima de `R$ 10.000,00` ou exclusão física de apostador com transações vinculadas.

**Exemplo adicional (`ErroResposta` — RN01):**

```json
{
  "status": 409,
  "mensagem": "É necessário ter 18 anos ou mais para se cadastrar",
  "campos": []
}
```

**Erros:** `400` (dados/parâmetros inválidos), `401` (autenticação necessária ou credenciais inválidas), `403` (acesso negado por papel ou recurso de outro apostador), `404` (registro inexistente), `409` (regra de negócio violada, unicidade ou exclusão física bloqueada por dependentes), sempre com mensagens em português e sem stack trace (`server.error.include-stacktrace=never`).

## 12. Decisões do projeto

| Decisão | Opções | Escolha |
|---|---|---|
| Lombok | Usar `@Data` ou getters/setters manuais | **Não** (getters/setters explícitos nas entidades e `record` nos DTOs) |
| Status de criação | `201` ou `202` | **`201 Created`** |
| Saldo inicial do apostador (D1) | `0,00` ou bônus inicial | **`0,00`** (definido pelo sistema; `saldo` enviado no JSON é ignorado — RNF27) |
| Exclusão de registros com dependentes | Exclusão lógica (`@SQLDelete`) ou exclusão física bloqueada | **Exclusão física bloqueada com `409 Conflict`** quando houver dependentes |
| Banco | H2 em memória ou MySQL com Docker | **H2 em memória** |
| CORS | Proxy do Angular ou configuração no Spring | **Proxy do Angular** |
| Login (Spring Security) | Não adotar ou adotar como extra | **Adotado na Fase 4 (decisão D2 = sim)**: `formLogin` em `/api/auth/login`, BCrypt, sessão de 30 min, 401 JSON sem redirecionamento e CSRF SPA |
| Limite máximo por depósito (D3) | Sem teto ou teto por operação | **R$ 10.000,00 por depósito** (`LIMITE_MAXIMO_DEPOSITO`, retorna HTTP `409` se excedido) |
| Idioma dos nomes no código | Português (como nas entidades da AV4) | **Português** |

## 13. Coleção de requisições

Coleção do Thunder Client versionada em `docs/thunder-client/`, cobrindo todos os endpoints.

## 14. Referências

- Aula 301 – Instalando e Configurando o Angular (`301_Instalando_e_Configurando_o_Angular.pdf`)
- Documento AV4 – Desenvolvimento de Sistemas em Arquitetura MVC (`AV4.pdf`)
- Barema da Avaliação IV – Projeto MVC (`AV4_BAREMA_PROJETO_MVC.pdf`)
- Especificação de RF/RN/RNF por tema (`AV4_ProjetosMVC_RF_RN.pdf`)
- Martin Fowler – [Data Transfer Object](https://martinfowler.com/eaaCatalog/dataTransferObject.html)
- Baeldung – [Persisting enums in JPA](https://www.baeldung.com/jpa-persisting-enums-in-jpa) e [Validações com enums](https://www.baeldung.com/javax-validations-enums)
- Vlad Mihalcea – [Melhor forma de mapear @OneToMany](https://vladmihalcea.com/the-best-way-to-map-a-onetomany-association-with-jpa-and-hibernate/)
- [Spring Initializr](https://start.spring.io) · [Angular](https://angular.dev) · [Angular Material](https://material.angular.io)
