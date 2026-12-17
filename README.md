# 🎰 Sistema de Cassino Online (créditos fictícios)

> **AV4 – Desenvolvimento de Sistemas em Arquitetura MVC**
> Universidade do Estado da Bahia (UNEB) · Departamento de Ciências Exatas e da Terra, Campus I
> Colegiado de Sistemas de Informação · Semestre 2026.2
> Disciplina: Linguagem de Programação III · Professor: Vagner Fonseca

⚠️ **Aviso:** o sistema trabalha **exclusivamente com créditos fictícios**. Não há integração com meios de pagamento reais.

📋 O andamento do planejamento está em [`TAREFAS.md`](TAREFAS.md).

---

## 1. Tema e objetivo

Sistema web de apostas em eventos (esportivos ou similares) com carteira de créditos fictícios, desenvolvido em arquitetura **MVC**, com separação clara entre Model, Controller e View.

A **base conceitual** do projeto é o material da aula *301 – Instalando e Configurando o Angular* (Angular + Spring, prof. Vagner Fonseca), que constrói um CRUD de cursos e aulas. Os padrões dessa aula são reaproveitados aqui (ver seção 6).

## 2. Integrantes

| Nome | Responsabilidade principal |
|---|---|
| Lucas Vinicius | _a definir_ |
| _Integrante 2_ | _a definir_ |
| _Integrante 3_ | _a definir_ |
| _Integrante 4_ | _a definir_ |
| _Integrante 5_ | _a definir_ |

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
| Opcionais | Spring Security (login/sessão), Docker + MySQL | sim | _se adotados_ |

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
| `Category` / `Status` (enums) | `StatusEvento`, `StatusAposta`, `TipoTransacao` |
| Status Ativo/Inativo (soft delete) | Apostador inativado |
| `CoursePageDTO` | `EventoPageDTO`, `ApostadorPageDTO` |
| `AppUser` + login com sessão | Opcional (não exigido pela AV4) |

## 7. Modelo de dados

**Entidades:** `Apostador`, `Evento`, `OpcaoAposta`, `Aposta`, `Transacao`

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
    │   └── security/                 # opcional (Spring Security)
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

| Cenário | Dado | Regra demonstrada |
|---|---|---|
| Cadastro com saldo inicial zerado | Todos os 5 apostadores iniciais com `saldo = 0.00` | Decisão D1 / RNF27 |
| Limite de maioridade (18 anos hoje) | `Lucas Pereira` (`LocalDate.now().minusYears(18)`) | RN01 |
| Evento já encerrado | Evento `5` (`Djokovic x Alcaraz`, `ENCERRADO`) e opções `10`/`11` | RN03 / UC04 / UC05 (`409` em alteração/exclusão) |
| Evento já iniciado | Evento `4` (`FURIA x MIBR`, início há 2 horas) | RN03 (preparo para Fase 6) |
| Evento cancelado | Evento `6` (`Verstappen x Hamilton`, `CANCELADO`) | RN04 (preparo para Fase 7) |
| Menor de 18 anos / odd ≤ 1,00 | Testados via requisições `POST`/`PUT` na coleção Thunder Client | RN01 (`409`) / RN05 (`400`) |
| Apostador com saldo baixo | Todos iniciam com `saldo = 0.00` (depósitos entram na Fase 5) | RN02 (preparo para Fases 5–6) |

## 11. Endpoints

### Fases 1–3 (implementados)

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

### Fases 5–7 (planejados)

| Método | Endpoint | Descrição | Status de sucesso |
|---|---|---|---|
| `POST` | `/api/apostadores/{id}/depositos` | Depósito de créditos fictícios | `201` |
| `GET` | `/api/apostadores/{id}/transacoes` | Extrato da carteira | `200` |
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

### Exemplos de JSON (Eventos, Opções de Aposta e Apostadores)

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

**Exemplo de erro padronizado (`ErroResposta` — `400`, `404` ou `409`):**

```json
{
  "status": 409,
  "mensagem": "É necessário ter 18 anos ou mais para se cadastrar",
  "campos": []
}
```

**Erros:** `400` (dados/parâmetros inválidos), `404` (registro inexistente), `409` (regra de negócio violada, unicidade ou exclusão física bloqueada por dependentes), sempre com mensagens em português e sem stack trace (`server.error.include-stacktrace=never`).

## 12. Decisões do projeto

| Decisão | Opções | Escolha |
|---|---|---|
| Lombok | Usar `@Data` ou getters/setters manuais | **Não** (getters/setters explícitos nas entidades e `record` nos DTOs) |
| Status de criação | `201` ou `202` | **`201 Created`** |
| Saldo inicial do apostador (D1) | `0,00` ou bônus inicial | **`0,00`** (definido pelo sistema; `saldo` enviado no JSON é ignorado — RNF27) |
| Exclusão de registros com dependentes | Exclusão lógica (`@SQLDelete`) ou exclusão física bloqueada | **Exclusão física bloqueada com `409 Conflict`** quando houver dependentes |
| Banco | H2 em memória ou MySQL com Docker | **H2 em memória** |
| CORS | Proxy do Angular ou configuração no Spring | **Proxy do Angular** |
| Login (Spring Security) | Não adotar ou adotar como extra | **Não adotado nas Fases 0–3** (avaliado na Fase 4) |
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
