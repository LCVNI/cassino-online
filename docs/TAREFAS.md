# ✅ Lista de Tarefas – Sistema de Cassino Online (AV4 LP3)

## Legenda de status

Substitua o espaço dentro dos colchetes conforme o andamento:

| Status | Como escrever |
|---|---|
| Não iniciada | `[ ]` |
| Em andamento | `[⏳]` |
| Concluída | `[✅]` |

**Exemplo:** `- [⏳] Implementar RN02 em ApostaService`

**Referências:** RF/RN/RNF conforme `AV4_ProjetosMVC_RF_RN.pdf`; critérios A1 a F3 conforme `AV4_BAREMA_PROJETO_MVC.pdf`; **📘 301** indica conceito da aula *301 – Instalando e Configurando o Angular* (base conceitual do projeto).

---

## 🗂️ 0. Planejamento e ambiente

### 0.1 Planejamento geral
- [✅] Registrar o tema "Sistema de Cassino Online" e os integrantes na planilha do TEAMS
- [ ] Definir a divisão de tarefas entre os integrantes
- [ ] Criar o repositório Git e combinar o fluxo de commits (RNF30)
- [ ] Definir valores ajustáveis e documentá-los (mínimo/máximo de aposta, ex.: 1 a 1.000)
- [✅] Desenhar o diagrama de classes/ER das 5 entidades
- [ ] Definir se serão implementados os desejáveis RF08, RF09 e RF10
- [ ] Fechar as decisões em aberto do README (Lombok, 201 vs 202, H2 vs MySQL, CORS, login, idioma dos nomes)
- [ ] Escolher um único idioma para nomes no código (a AV4 usa português: Apostador, Evento...) e não misturar com termos da aula (Course, Lesson) (D2)

### 0.2 Ambiente de desenvolvimento (📘 301)
- [✅] Instalar Node.js (Windows/macOS: instalador; Linux: nvm) e conferir com `node -v`
- [✅] Instalar o Angular CLI (`npm install -g @angular/cli`) e conferir com `ng --version`
- [✅] Instalar o JDK e o Maven
- [ ] Windows: configurar `JAVA_HOME`, `M2_HOME` e o `Path` (`%JAVA_HOME%\bin`, `%M2_HOME%\bin`)
- [ ] Instalar o VS Code e as extensões: Angular Extension Pack, Oracle Java, Java + Spring Extension Pack, Spring Boot Extension Pack, Thunder Client
- [✅] Criar o projeto backend pelo Spring Initializr (VS Code ou start.spring.io)
- [✅] Criar o projeto frontend (`ng new`) e adicionar o Angular Material (`ng add @angular/material`)
- [ ] Validar o ambiente: endpoint de teste no backend (estilo `HelloController`) e `ng serve` abrindo no navegador

---

## ⚙️ 1. BACKEND (Spring Boot)

### 1.1 Estrutura e configuração (D1, D2)
- [✅] Gerar o projeto com as dependências Web, JPA, Validation (`spring-boot-starter-validation`) e o banco escolhido
- [✅] Criar os pacotes `controller`, `service`, `repository`, `model`, `dto`, `dto/mapper`, `enums`, `exception` (RNF01)
- [✅] Configurar `application.properties` (banco, `server.error.include-stacktrace=never`, `server.error.include-message=never`) (RNF19) 📘 301
- [✅] Habilitar o console do H2 e conferir em `/h2-console` 📘 301
- [✅] Configurar CORS no Spring, se não usar o proxy do Angular (RNF16)
- [✅] Padronizar nomenclatura: PascalCase/camelCase e sufixos de papel (RNF05)
- [✅] Decidir sobre Lombok (`@Data`) ou getters, setters e `toString` manuais (a aula 301 termina sem Lombok) 📘 301

### 1.2 Model, enums e DTOs
- [✅] Criar entidade `Apostador`
- [✅] Criar entidade `Evento`
- [✅] Criar entidade `OpcaoAposta`
- [ ] Criar entidade `Aposta`
- [ ] Criar entidade `Transacao`
- [⏳] Criar os enums `StatusEvento`, `StatusAposta`, `TipoTransacao` com o texto exibido ("Aberto", "Ganha"...), `getValue()` e `toString()` (RNF09) 📘 301
- [ ] Criar um `AttributeConverter` por enum (`@Converter(autoApply = true)`) e usar `@Convert` nas entidades 📘 301
- [ ] Criar a anotação `@ValueOfEnum` e o `ValueOfEnumValidator` para validar enums nos DTOs, com mensagem em português 📘 301
- [⏳] Criar DTOs como `record`, com Bean Validation nos campos (RNF04, RNF17) 📘 301
- [✅] Criar `PageDTO` por listagem principal (lista + `totalElements` + `totalPages`) 📘 301
- [⏳] Criar os `Mapper` (`@Component`) com `toDTO` e `toEntity` 📘 301
- [⏳] No `toEntity`/atualização, não copiar campos controlados pelo sistema (id, saldo, status, totais) vindos do cliente (RNF27)

### 1.3 Relacionamentos e persistência (RNF07)
- [✅] Mapear Evento 1:N OpcaoAposta com `@OneToMany(cascade = ALL, orphanRemoval = true, mappedBy = ...)` 📘 301
- [✅] Mapear o lado dono com `@ManyToOne(fetch = LAZY, optional = false)` e `@JoinColumn(nullable = false)` 📘 301
- [ ] Mapear Apostador 1:N Aposta, OpcaoAposta 1:N Aposta e Apostador 1:N Transacao
- [✅] Evitar expor a referência de volta ao pai no JSON (usar DTOs em vez de `@JsonProperty(WRITE_ONLY)` nas entidades) 📘 301
- [ ] Na atualização de Evento, sincronizar a lista de opções (limpar e readicionar, como na aula) e tratar opção que já possui apostas (bloquear com 409)
- [ ] Aplicar exclusão lógica (`@SQLDelete` + `@SQLRestriction`, status Ativo/Inativo) onde houver dependentes, ex.: Apostador 📘 301 *(decisão do projeto: exclusão física bloqueada com HTTP 409 quando houver dependentes)*
- [ ] Verificar o efeito da exclusão lógica nos relacionamentos (registro inativo some das consultas)

### 1.4 Repositories
- [⏳] Criar repositories (`JpaRepository`) das 5 entidades, somente acesso a dados (RNF03) 📘 301
- [⏳] Criar consultas no banco para buscas e filtros (métodos derivados do Spring Data ou JPQL), sem `findAll()` + filtro em memória (RNF14)
- [✅] Usar `Pageable`/`PageRequest` na listagem principal (RNF14) 📘 301

### 1.5 Services e regras de negócio (E1)
- [⏳] Construir os services com injeção por construtor e `@Validated` 📘 301
- [⏳] `findById` com `orElseThrow(RecordNotFoundException)` 📘 301
- [✅] **RF01** – CRUD de apostadores
- [✅] **RF02** – CRUD de eventos
- [✅] **RF03** – Manter opções de aposta com odd
- [ ] **RF04** – Registrar aposta com cálculo do retorno potencial
- [ ] **RF05** – Encerrar evento e liquidar apostas automaticamente
- [ ] **RF06** – Depósito de créditos e extrato da carteira
- [ ] **RF07** – Histórico de apostas por apostador
- [✅] **RN01** – Validar idade mínima de 18 anos no cadastro
- [ ] **RN02** – Validar saldo, debitar valor e gerar transação
- [ ] **RN03** – Bloquear aposta em evento não Aberto ou já iniciado
- [ ] **RN04** – Liquidação (Ganha, Perdida, Anulada/estorno) sem liquidar duas vezes
- [⏳] **RN05** – Validar faixa do valor da aposta e odd > 1,00 *(odd > 1,00 implementada na Fase 2; faixa do valor pertence à Fase 6)*
- [⏳] Usar `BigDecimal` nos valores e `LocalDate`/`LocalDateTime` nas datas (RNF10)
- [ ] Garantir que registro de aposta e liquidação sejam transacionais (`@Transactional`)
- [⏳] Comentar as regras de negócio não óbvias nos services (D3)

### 1.6 Controllers e API REST (C1, D2)
- [⏳] Criar `@RestController` + `@RequestMapping("/api/...")` em substantivos no plural, sem verbos na URL (RNF12)
- [✅] Usar GET, POST, PUT e DELETE conforme a semântica
- [⏳] Usar `@ResponseStatus` para 201 (criação) e 204 (exclusão) (RNF13) 📘 301
- [⏳] Listagem com `@RequestParam page` (`@PositiveOrZero`) e `pageSize` (`@Positive @Max(100)`), retornando `PageDTO` 📘 301
- [ ] Configurar `spring.data.web.pageable.*` no `application.properties`, se necessário 📘 301
- [⏳] Validar o id com `@PathVariable @NotNull @Positive` e o corpo com `@RequestBody @Valid`, usando `@Validated` na classe (RNF17) 📘 301
- [✅] Garantir que controllers não acessem repository nem tenham regra de negócio (RNF02)
- [ ] Criar o endpoint de encerramento de evento (ex.: `POST /api/eventos/{id}/encerramento`) sem verbo na URL

### 1.7 Validação e tratamento de erros (E3)
- [✅] Criar `RecordNotFoundException` (404) 📘 301
- [✅] Criar exceção de regra de negócio (409) (RNF13)
- [✅] Criar `@RestControllerAdvice` global (`ApplicationControllerAdvice`) e mantê-lo no pacote `exception` (RNF18) 📘 301
- [✅] Tratar `MethodArgumentNotValidException` (corpo inválido) 📘 301
- [✅] Tratar `ConstraintViolationException` (id e parâmetros inválidos) 📘 301
- [✅] Tratar `MethodArgumentTypeMismatchException` (id "abc") **com mensagem em português** (a da aula está em inglês) 📘 301
- [⏳] Traduzir as mensagens padrão do Bean Validation e do `@ValueOfEnum` para português (RNF19)
- [✅] Testar via API: id inexistente (404), id inválido (400), campo vazio (400) e RN violada (409)

### 1.8 Segurança (F3)
- [✅] Verificar que não há SQL montado por concatenação (RNF26)
- [⏳] Impedir que o cliente defina id, saldo e status via JSON (RNF27)

### 1.9 Desejáveis
- [ ] **RF08** – Limite diário de valor apostado
- [ ] **RF09** – Aposta múltipla
- [ ] **RF10** – Ranking de apostadores por lucro

---

## 🗄️ 2. BANCO DE DADOS (JPA/Hibernate)

- [✅] Escolher o banco (H2 em memória ou relacional) (RNF06)
- [✅] Mapear relacionamentos com `@OneToMany` e `@ManyToOne`, sem ids soltos (RNF07)
- [⏳] Definir restrições de coluna (`nullable`, `length`, `unique`) coerentes com as RN (RNF09) 📘 301
- [⏳] Usar `BigDecimal` para valores monetários e `LocalDate`/`LocalDateTime` para datas (RNF10)
- [⏳] Criar a carga inicial com `CommandLineRunner` (bean `initDatabase`), com 5 ou mais registros por entidade (RNF08) 📘 301
- [ ] Na carga, salvar o Evento junto com suas opções (cascade), como a aula faz com Course e Lesson 📘 301
- [⏳] Incluir na carga casos de violação: saldo baixo, menor de idade, evento encerrado, evento cancelado
- [✅] Testar exclusão de registro com dependentes (bloqueio com mensagem, cascata ou exclusão lógica) (F2)
- [ ] Conferir no console do banco o resultado do CRUD 📘 301

---

## 🖥️ 3. FRONTEND (Angular)

### 3.1 Estrutura e rotas (A1, A2)
- [ ] Organizar por funcionalidade: `components`, `model`, `services`, `guards` e rotas (RNF01) 📘 301
- [ ] Criar a pasta `shared` com `components`, `pipes` e `form` 📘 301
- [ ] Usar componentes standalone e injeção com `inject()` 📘 301
- [ ] Declarar rotas lazy por funcionalidade (`loadChildren` + `*.routes.ts`) e redirecionar `''` para a tela inicial 📘 301
- [ ] Separar componente de **página** e componente de **lista** (lista com `input()` e `output()` para add, edit, remove) (A1) 📘 301
- [ ] Criar rotas `new` e `edit/:id` e navegar com `Router` + `ActivatedRoute` 📘 301
- [ ] Criar `ResolveFn` (resolver) que carrega o registro em `edit/:id`, retornando um registro vazio em `new` (RNF21) 📘 301
- [ ] Testar abrir `edit/:id` direto pela barra de endereço e com F5
- [ ] Criar a página inicial com menu de navegação persistente (`mat-toolbar` no `app.html`) 📘 301
- [ ] Garantir fluxo completo só pela interface, com ações de cancelar/voltar (`Location.back()`) e retorno à listagem 📘 301

### 3.2 Telas
- [ ] Apostadores: listagem, cadastro e edição
- [ ] Eventos: listagem, cadastro e edição, com **opções de aposta em `FormArray`** (adicionar/remover odds) 📘 301
- [ ] Registrar aposta com exibição do retorno potencial antes de confirmar
- [ ] Encerrar evento com seleção da opção vencedora
- [ ] Carteira: depósito e extrato
- [ ] Histórico de apostas com status
- [ ] Estado vazio com mensagem em todas as listagens

### 3.3 Integração com o backend (C1, C2, C3)
- [ ] Criar interfaces (models) para tipar os dados, incluindo `Page` genérico por listagem 📘 301
- [ ] Centralizar chamadas HTTP em services com `HttpClient` e `provideHttpClient` no `app.config.ts`, nunca nos componentes (RNF15) 📘 301
- [ ] Definir a URL da API em constante única por service (`private readonly API = 'api/...'`) 📘 301
- [ ] Criar `proxy.conf.js` (`/api` → `http://localhost:8080/`), ajustar o script `start` e rodar com `npm run start` (RNF16) 📘 301
- [ ] Service com `save()` decidindo entre `post` (criar) e `put` (atualizar) conforme haja `id`, mais `loadById` e `remove` 📘 301
- [ ] Listar com `async` pipe e `@if ... @else` (new control flow) 📘 301
- [ ] Recarregar a lista após criar/excluir com `BehaviorSubject` + `switchMap` (sem F5) (C2) 📘 301
- [ ] Tratar erros de carregamento com `catchError` e `ErrorDialog`, retornando lista vazia 📘 301
- [ ] Exibir a mensagem específica enviada pelo backend ao violar RN (C3)
- [ ] Tratar backend desligado com mensagem amigável, sem travar a tela

### 3.4 Interface e usabilidade (B1 a B4)
- [ ] Aplicar o Angular Material de forma consistente (toolbar, card, table, form-field, select, icon, button) (RNF23) 📘 301
- [ ] Definir classes de botão (`btn-primary`, `btn-warn`, `btn-accent`) em `styles.scss` 📘 301
- [ ] Exibir `mat-spinner` enquanto os dados carregam (B4) 📘 301
- [ ] Usar `mat-paginator` ligado ao `PageDTO` (`pageIndex`, `pageSize`, `length`, `(page)`) 📘 301
- [ ] Criar `ConfirmationDialog` compartilhado e usá-lo antes de excluir (B4) 📘 301
- [ ] Criar `ErrorDialog` compartilhado, com título e texto em português (B4) 📘 301
- [ ] Usar `MatSnackBar` para mensagens de sucesso/erro (B4) 📘 301
- [ ] Criar pipe próprio (ex.: ícone/cor por status) e usar pipes nativos para moeda (`currency`) e data (`date`) (B4) 📘 301
- [ ] Reactive Forms com `NonNullableFormBuilder` e `Validators` (`required`, `minLength`, `maxLength`) (RNF20) 📘 301
- [ ] Exibir `mat-error` junto ao campo e `mat-hint` com contador, quando fizer sentido 📘 301
- [ ] Criar `FormUtilsService` (mensagens de erro, `validateAllFormFields`, erros do `FormArray`) 📘 301
- [ ] Bloquear o envio com formulário inválido (`markAllAsTouched` + `return`) 📘 301
- [ ] Botão Salvar com `type="submit"` ligado ao formulário e Cancelar com `type="button"` 📘 301
- [ ] Testar responsividade em 360, 768 e 1280 px, sem rolagem horizontal (RNF22); a tabela e o `mat-card` da aula precisam de ajuste (largura fixa de 80%, `mat-table` sem rolagem própria)
- [ ] Adicionar `aria-label` nos botões só com ícone, rótulos (`mat-label`) nos campos e checar o teclado e o contraste (RNF25) 📘 301

---

## 📦 4. DOCUMENTAÇÃO E ENTREGA (D3)

- [ ] Completar o README (integrantes, versões, passo a passo, dados de teste, endpoints com JSON) (RNF28)
- [⏳] Montar a coleção do Thunder Client cobrindo todos os endpoints (RNF29) 📘 301
- [ ] Conferir que todos os integrantes têm commits no Git (RNF30)
- [ ] Executar o projeto do zero seguindo o README
- [ ] Ensaiar a apresentação: fluxo principal, testes de RN pela API e os 3 casos de erro
- [ ] Combinar a divisão interna dos pontos e informar ao professor por escrito

---

## ⚠️ 5. Ajustes ao reaproveitar a aula 301

A aula é a base, mas alguns trechos dos slides precisam de correção antes de entrar no projeto, porque o barema penaliza:

- [ ] Remover o texto provisório `<p>courses works!</p>` do template (B1)
- [ ] Trocar textos em inglês ("Error!", "should be of type", mensagem padrão do `@ValueOfEnum`) por português (C3, E3)
- [ ] Colocar o `aria-label` no `<button>` e não só no `<mat-icon>` (botões adicionar/remover aula) (B3)
- [ ] Corrigir `onRemove` do componente de lista, que emite `edit` em vez de `remove`
- [ ] Corrigir o typo `cass="btn-warn"` (deveria ser `class`)
- [ ] Padronizar `id` vs `_id` no model e no `update()` do service
- [ ] Conferir imports que faltam nos slides (ex.: `JsonProperty` na entidade) e o `@Injectable` do service (o slide mostra `Service`)
- [ ] Conferir a porta do MySQL (o slide mostra `3606`; a padrão é `3306`), se adotar MySQL
- [ ] Não copiar `deleteAll()` no `CommandLineRunner` se o banco for persistente
- [ ] Preencher o que a aula não cobre: filtros por consulta no banco (RNF14), `BigDecimal`/`LocalDate`, `@Transactional`, status 409 e responsividade

---

## 🚀 6. Extras opcionais (fora do barema)

### 6.1 Login com Spring Security (📘 301)
> Não é exigido pela AV4. Sessão + CSRF exigem token e cookie nas chamadas do Thunder Client, o que complica a verificação da API pelo avaliador. Só adotar se o resto estiver concluído.
- [ ] Entidade `AppUser`, `AppUserRepository` e `AppUserDetailsService`
- [ ] `SecurityConfig` (formLogin, logout, CSRF SPA, sessão, `PasswordEncoder`)
- [ ] `AuthController` (`/api/auth/csrf`, `/api/auth/me`)
- [ ] Frontend: tela de login, `AuthService` (signals), `authGuard` e `authInterceptor` (401)
- [ ] Liberar `/h2-console` só em desenvolvimento

### 6.2 Docker e MySQL (📘 301)
- [ ] `compose.yaml` com MySQL e `spring-boot-docker-compose`
- [ ] `Dockerfile` do Spring e do Angular, ajustando o `proxy.conf.js` para o nome do container
- [ ] Documentar no README como subir com `docker-compose up --build`
