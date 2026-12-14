# Guia de Estilo – Sistema de Cassino Online

> AV4 · Linguagem de Programação III · UNEB · 2026.2 · Spring Boot + Angular
> Este documento define **como escrevemos** código, API, interface e commits neste projeto.
> Ele é complementar ao `README.md` (que explica como **executar**) e aos casos de uso (que explicam **o que** o sistema faz).

**Como usar:** em dúvida, consulte este guia antes de abrir um *pull request*. Se uma regra não fizer sentido, proponha a mudança aqui (e não apenas no seu código), para o projeto continuar consistente.

---

## 0. Princípios

1. **Consistência vence preferência pessoal.** Um estilo uniforme vale mais do que o "melhor" estilo de cada integrante.
2. **Camadas com papel único.** Controller recebe e delega; Service decide; Repository acessa dados (RNF02, RNF03).
3. **Regra de negócio mora no backend.** Validar só no frontend não conta como implementado (barema E1).
4. **O código explica o "o quê"; o comentário explica o "porquê".** Comente regras não óbvias (RN02, RN04), não o óbvio.
5. **Créditos fictícios, sempre.** Nenhum texto, nome ou tela pode sugerir dinheiro real ou pagamento real.

---

## 1. Idioma e nomenclatura (vale para todo o projeto)

| Elemento | Idioma | Exemplo |
|---|---|---|
| Termos de domínio (classes, campos, rotas, tabelas) | **Português**, sem acento | `Apostador`, `OpcaoAposta`, `saldo`, `/api/apostas` |
| Sufixos de papel e termos técnicos | Inglês | `Controller`, `Service`, `Repository`, `DTO`, `Mapper` |
| Mensagens ao usuário e de erro | **Português com acento** | `Saldo insuficiente` |
| Mensagens de commit | Tipo em inglês, descrição em português | `feat(aposta): valida saldo antes de debitar` |

**Regras gerais**

- Sem acentos, espaços ou `ç` em identificadores (`liquidacao`, não `liquidação`).
- Nomes expressivos. Proibido: `aux`, `teste`, `x`, `Classe1`, `dados2` (barema D2).
- Nunca misturar idiomas dentro do mesmo nome (`getApostaByUsuario` → `buscarApostasDoApostador`).
- Siglas tratadas como palavra: `ApostaDto` é aceitável, mas **neste projeto usamos `DTO` em maiúsculas** (alinhado ao material 301): `ApostaResponseDTO`.
- Constantes: `UPPER_SNAKE_CASE`. Enums: tipo em PascalCase, valores em `UPPER_SNAKE_CASE`.

---

## 2. Backend (Java / Spring Boot)

### 2.1 Formatação

- Indentação de **4 espaços**, sem tabs. Linhas com até **120 caracteres**.
- Chaves no estilo K&R (abre na mesma linha). Sempre usar chaves em `if`, mesmo de uma linha.
- Imports sem `*`, ordenados pelo formatador automático (ver seção 7).
- Um tipo público por arquivo; o nome do arquivo é o nome da classe.

### 2.2 Pacotes

Pacote raiz sugerido: `com.uneb.lp3.cassino` (o material 301 usa `com.uneb.lp3.spring_project`; o grupo pode manter o padrão do material, desde que seja uniforme).

```
com.uneb.lp3.cassino
├── CassinoApplication.java
├── controller/      ApostaController, EventoController, ApostadorController, AuthController ...
├── service/         ApostaService, EventoService, LiquidacaoService, CarteiraService ...
├── repository/      ApostaRepository, EventoRepository ...
├── model/           Apostador, Evento, OpcaoAposta, Aposta, Transacao   (entidades JPA)
├── enums/           StatusEvento, StatusAposta, TipoTransacao
├── dto/             ApostaRequestDTO, ApostaResponseDTO ...
│   └── mapper/      ApostaMapper, EventoMapper ...
├── exception/       RegistroNaoEncontradoException, RegraNegocioException, ApplicationControllerAdvice
├── security/        SecurityConfig, AppUserDetailsService        (se o UC01 for implementado)
└── config/          CorsConfig, DadosIniciais (CommandLineRunner)
```

> O `ApplicationControllerAdvice` fica em `exception/` (no material 301 ele está em `controller/`; aqui centralizamos tudo que é tratamento de erro).

### 2.3 Nomes de classes, métodos e atributos

| Elemento | Convenção | Exemplo |
|---|---|---|
| Classe | PascalCase + **sufixo de papel** | `ApostaController`, `ApostaService`, `ApostaRepository` |
| Entidade | PascalCase, singular, sem sufixo | `Aposta`, `OpcaoAposta` |
| DTO | `<Entidade><Papel>DTO` | `ApostaRequestDTO`, `ApostaResponseDTO` |
| Exceção | PascalCase + `Exception` | `SaldoInsuficienteException` |
| Método | camelCase, **verbo no infinitivo** | `registrarAposta`, `liquidarEvento` |
| Atributo/variável | camelCase, substantivo | `valorApostado`, `oddRegistrada` |
| Booleano | prefixo `is`/`tem`/`pode` | `isAberto`, `temApostas` |
| Constante | UPPER_SNAKE_CASE | `VALOR_MINIMO_APOSTA` |

Verbos padrão dos métodos de **Service**: `listar`, `buscarPorId`, `criar`, `atualizar`, `excluir`, mais verbos de domínio (`registrar`, `liquidar`, `encerrar`, `cancelar`, `depositar`).

### 2.4 Camadas

**Controller** (RNF02)
- Só: receber a requisição, acionar `@Valid` e delegar ao Service.
- **Proibido**: injetar `Repository`, conter `if` de regra de negócio ou montar entidades manualmente.
- Anotar a classe com `@Validated` e validar ids com `@NotNull @Positive`.
- Devolver DTOs, nunca entidades JPA (RNF04).

**Service** (RNF03)
- Concentra toda a regra de negócio (RN01–RN05).
- Operações que alteram saldo, aposta ou transação usam `@Transactional` (apostar, depositar, encerrar e cancelar evento).
- Lança exceções de domínio; **não** devolve `null` nem códigos de erro.
- Um Service não monta resposta HTTP.

**Repository**
- Apenas Spring Data JPA (`extends JpaRepository<Entidade, Long>`).
- Buscas e filtros por **métodos derivados ou JPQL com parâmetros nomeados**, nunca `findAll()` seguido de filtro em memória (RNF14).
- **Proibido** concatenar texto em SQL/JPQL com dados do usuário (RNF26).

```java
// BOM
@Query("select a from Aposta a where a.evento.id = :eventoId and a.status = :status")
List<Aposta> buscarPorEventoEStatus(@Param("eventoId") Long eventoId,
                                    @Param("status") StatusAposta status);

// RUIM (SQL injection e filtro em memória)
// em.createQuery("select a from Aposta a where a.status = '" + status + "'")
// repository.findAll().stream().filter(a -> a.getStatus() == status)
```

### 2.5 Entidades e banco de dados

- Chave primária `Long id` com `@GeneratedValue(strategy = GenerationType.IDENTITY)` (ou `AUTO`, como no material 301; escolher um e manter).
- Relacionamentos **mapeados com anotações** (`@ManyToOne`, `@OneToMany(mappedBy = ...)`); nunca `Long apostadorId` solto (RNF07).
- `@ManyToOne(fetch = FetchType.LAZY)` por padrão.
- Restrições de coluna coerentes com as RN: `nullable = false`, `length`, `unique` (RNF09).
- Valores monetários e odds em `BigDecimal`; datas em `LocalDate`/`LocalDateTime` (RNF10).
- Status e tipos como **enum** com `@Enumerated(EnumType.STRING)` (nunca `ORDINAL`).

| Campo | Tipo Java | Coluna |
|---|---|---|
| Valor apostado, saldo, prêmio | `BigDecimal` | `precision = 12, scale = 2` |
| Odd | `BigDecimal` | `precision = 6, scale = 2` (sempre maior que 1,00 – RN05) |
| Data/hora de início do evento | `LocalDateTime` | `data_hora_inicio` |
| Data de nascimento | `LocalDate` | `data_nascimento` |

- Tabelas e colunas em `snake_case` (`opcao_aposta`, `data_hora_inicio`).
- A **odd é copiada para a aposta** no momento do registro (campo `oddRegistrada`); nunca recalcular a partir da opção (RN04).

```java
public enum StatusAposta { PENDENTE, GANHA, PERDIDA, ANULADA }
public enum StatusEvento { ABERTO, ENCERRADO, CANCELADO }
public enum TipoTransacao { DEPOSITO, APOSTA, PREMIO, ESTORNO }
```

**Dados iniciais** (RNF08): mínimo de 5 registros por entidade principal, em `config/DadosIniciais` (`CommandLineRunner`), **incluindo casos que violam regras** para a demonstração: evento já encerrado, evento já iniciado, apostador com saldo baixo e apostador perto de 18 anos.

### 2.6 DTOs e mapeamento (RNF04, RNF27)

- DTOs como `record` com Bean Validation nos componentes.
- **Campos controlados pelo sistema** (`id`, `saldo`, `status`, `oddRegistrada`) **não existem** no DTO de entrada. A atualização copia só os campos editáveis para a entidade encontrada.
- Conversão em classes `*Mapper` (`@Component`) no pacote `dto.mapper`.

```java
public record ApostaRequestDTO(
        @NotNull @Positive Long opcaoId,
        @NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal valor) {
}
```

> O apostador da aposta vem da **sessão autenticada**, nunca do corpo do JSON.

### 2.7 API REST

**URLs**: recursos como substantivos **no plural**, minúsculas, sem verbos (RNF12). Ações que não são CRUD viram **sub-recursos**.

| Operação | Método e URL | Sucesso |
|---|---|---|
| Listar (paginado) | `GET /api/eventos?page=0&size=10` | 200 |
| Buscar um | `GET /api/eventos/{id}` | 200 |
| Criar | `POST /api/eventos` | **201** |
| Atualizar | `PUT /api/eventos/{id}` | 200 |
| Excluir | `DELETE /api/eventos/{id}` | 204 |
| Opções de um evento | `GET/POST /api/eventos/{eventoId}/opcoes` | 200 / 201 |
| Registrar aposta | `POST /api/apostas` | 201 |
| Encerrar evento | `POST /api/eventos/{id}/encerramento` | 200 |
| Cancelar evento | `POST /api/eventos/{id}/cancelamento` | 200 |
| Depositar | `POST /api/apostadores/{id}/depositos` | 201 |
| Extrato | `GET /api/apostadores/{id}/transacoes` | 200 |
| Ranking | `GET /api/ranking?inicio=&fim=` | 200 |

**Códigos de status** (RNF13)

| Situação | Código |
|---|---|
| Consulta ou atualização ok | 200 |
| Criação ok | **201** (o material 301 usa 202; RNF13 aceita ambos, mas aqui padronizamos 201) |
| Exclusão ok | 204 |
| Dado inválido (Bean Validation, id malformado) | 400 |
| Não autenticado | 401 |
| Sem permissão (ex.: extrato de outro apostador) | 403 |
| Registro inexistente | 404 |
| **Regra de negócio violada** (saldo insuficiente, evento fechado, dupla liquidação) | **409** |
| Erro inesperado | 500 (sem stack trace) |

**Corpo de erro padronizado** (decisão do grupo, em vez do texto puro do material 301, para o frontend exibir a mensagem exata):

```json
{
  "status": 409,
  "mensagem": "Saldo insuficiente para realizar a aposta",
  "campos": []
}
```

Em erro de validação, `campos` traz `{ "campo": "valor", "mensagem": "deve ser maior que zero" }`.

`application.properties` obrigatório: `server.error.include-stacktrace=never` e `server.error.include-message=never` (RNF19).

### 2.8 Exceções

| Exceção | Uso | HTTP |
|---|---|---|
| `RegistroNaoEncontradoException` | id inexistente | 404 |
| `RegraNegocioException` (base) | qualquer RN violada | 409 |
| `SaldoInsuficienteException extends RegraNegocioException` | RN02 | 409 |
| `EventoNaoAbertoException extends RegraNegocioException` | RN03 | 409 |
| `MethodArgumentNotValidException` / `ConstraintViolationException` | validação | 400 |
| `MethodArgumentTypeMismatchException` | id `abc` | 400 |

- Todas tratadas em **um único** `@RestControllerAdvice`. `try/catch` espalhado em controller é proibido (barema E3).
- Mensagens **em português**, indicando o campo ou a regra violada.

### 2.9 Comentários e Javadoc

- Javadoc em todo método público de **Service** que implementa regra de negócio, citando o código da regra.
- Comentário de linha apenas para "porquê" não óbvio.

```java
/**
 * Registra uma aposta (UC06).
 * RN02: debita o saldo e gera transação; RN03: evento deve estar ABERTO e não iniciado;
 * RN04: grava a odd vigente, que não muda se a opção for alterada depois.
 */
@Transactional
public ApostaResponseDTO registrar(Long apostadorId, ApostaRequestDTO dto) { ... }
```

---

## 3. Frontend (Angular / TypeScript)

### 3.1 Formatação

- **2 espaços**, aspas simples, ponto e vírgula, linhas de até 100 caracteres (padrão do Prettier do Angular CLI).
- Preferir `const`/`readonly`; evitar `any` (usar interfaces).
- Injeção com `inject()` e estado com `signal`, como no material 301.

### 3.2 Estrutura por funcionalidade (RNF01)

```
src/app
├── app.ts · app.html · app.scss · app.routes.ts · app.config.ts
├── auth/            auth-service.ts · auth-guard.ts · auth-interceptor.ts
├── login/           login.ts
├── apostadores/     apostadores/ · apostador-form/ · apostadores-lista/ · model/ · services/ · guards/
├── eventos/         eventos/ · evento-form/ · eventos-lista/ · opcoes/ · model/ · services/ · guards/
├── apostas/         apostar/ · historico/ · model/ · services/
├── carteira/        carteira/ · extrato/ · model/ · services/
├── ranking/         ranking/ · services/
└── shared/
    ├── components/  error-dialog/ · confirmation-dialog/
    └── pipes/       creditos-pipe.ts · status-pipe.ts
```

- **Componente de página** (contêiner, faz a chamada ao service) é separado do **componente de lista** (apresentação, recebe `input()` e emite `output()`), como o material 301 faz com `courses` e `courses-list`.

### 3.3 Nomes

Seguimos a convenção do material 301 (Angular recente): arquivos em `kebab-case` **sem** o sufixo `.component`, classes em PascalCase.

| Elemento | Arquivo | Classe |
|---|---|---|
| Página | `eventos.ts` | `Eventos` |
| Formulário | `evento-form.ts` | `EventoForm` |
| Lista | `eventos-lista.ts` | `EventosLista` |
| Service | `eventos-service.ts` | `EventosService` |
| Interface (model) | `evento.ts` | `Evento` |
| Guard / Resolver | `auth-guard.ts`, `evento-resolver.ts` | `authGuard`, `eventoResolver` |
| Pipe | `creditos-pipe.ts` | `CreditosPipe` |
| Seletor | — | prefixo `app-` (`app-eventos-lista`) |

- Métodos de evento de UI com prefixo `on` (`onAdd`, `onEdit`, `onRemove`, `onSubmit`).
- Observables terminam em `$` (`eventos$`).

### 3.4 Services e HTTP (RNF15)

- **Nenhuma** chamada HTTP em componente. Tudo em `*Service` com `HttpClient`.
- URL da API em **constante única** por service e dados tipados:

```ts
@Injectable({ providedIn: 'root' })
export class EventosService {
  private readonly API = 'api/eventos';
  private readonly http = inject(HttpClient);

  listar(page = 0, size = 10): Observable<EventoPage> {
    return this.http.get<EventoPage>(this.API, { params: { page, size } });
  }
}
```

- Usar o **proxy** (`proxy.conf.js`, `npm run start`) para evitar CORS (RNF16), como no material 301.
- Nunca confiar em IDs/saldo vindos de estado do cliente para decisões; o backend é a fonte da verdade.

### 3.5 Rotas (RNF21)

| Tela | Rota |
|---|---|
| Login / cadastro | `/login`, `/cadastro` |
| Eventos | `/eventos`, `/eventos/new`, `/eventos/edit/:id` |
| Opções do evento | `/eventos/:id/opcoes` |
| Apostar | `/apostas/new?eventoId=` |
| Histórico | `/apostas` |
| Carteira e extrato | `/carteira`, `/carteira/extrato` |
| Apostadores (admin) | `/apostadores`, `/apostadores/new`, `/apostadores/edit/:id` |
| Ranking | `/ranking` |

- Rotas com parâmetro usam **resolver** para carregar o registro ao abrir a URL direto ou recarregar.
- Rotas protegidas usam `canActivate: [authGuard]`; rota curinga `**` redireciona ao login.

### 3.6 Formulários e feedback (RNF20, RNF24)

- **Reactive Forms** (`NonNullableFormBuilder`) com `Validators`.
- Erro **junto ao campo** com `<mat-error>`; botão Salvar bloqueado enquanto inválido; `markAllAsTouched()` ao tentar enviar.
- Toda ação mostra: **carregamento** (`mat-spinner`/botão desabilitado), **resultado** (`MatSnackBar`, 5 s) e **confirmação antes de excluir/encerrar/cancelar** (`ConfirmationDialog`).
- Erro de regra de negócio (409): exibir **a mensagem enviada pelo backend** (`error.error.mensagem`) no `ErrorDialog`. Erro genérico ("Erro") só quando o backend não responde.
- Backend desligado: mensagem amigável, tela estável (nunca carregamento infinito).
- Listas vazias: mensagem explícita ("Nenhum evento aberto no momento").

### 3.7 Formatação de dados (pipes)

- Datas: `dd/MM/yyyy HH:mm` (registrar o locale `pt-BR` e `LOCALE_ID`).
- Créditos: pipe próprio `creditos` → `1.250,00 cr` (nunca `R$`); odd com 2 casas (`2,35`).
- Status: pipe `status` converte `PENDENTE` em "Pendente" etc., com ícone/cor (ver 4.4).

---

## 4. Interface e estilo visual

### 4.1 Base

- **Angular Material** em todas as telas, sem misturar com outro framework (RNF23).
- Tema Material 3, claro. Identidade: **verde** (cassino) como cor primária e **âmbar/dourado** como destaque. Confira a sintaxe do tema na versão instalada em material.angular.io/guide/theming.

| Papel | Cor | Uso |
|---|---|---|
| Primária | verde (`mat.$green-palette`) | barra superior, botão principal, links |
| Terciária / destaque | âmbar (`mat.$yellow-palette` ou `$orange-palette`) | botão "Adicionar", valores em destaque |
| Erro | vermelho do tema | exclusão, erros |
| Fundo | superfície do tema | páginas e cards |

- Classes utilitárias do material 301 mantidas: `btn-primary`, `btn-warn`, `btn-accent` (definidas em `styles.scss`).
- Fonte do tema (Roboto). Tamanhos: título de página 24 px, seção 18–20 px, corpo 14–16 px.
- **Texto provisório proibido** na entrega: `works!`, `Lorem ipsum`, `teste`, `Courses`, `Angular Project` (barema B1).

### 4.2 Espaçamento e layout

- Grade de **8 px** (8, 16, 24, 32). Cards com `margin: 2em auto` e `max-width: 80%` no desktop, 100% no celular.
- Toda tela tem: barra de navegação persistente, título da página, ação principal destacada e, em formulários, botões **Salvar** e **Cancelar/Voltar** (barema A2).
- Após salvar ou excluir, voltar à listagem **atualizada**.

### 4.3 Responsividade (RNF22, barema B2)

- Testar em **360 px, 768 px e 1280 px** (DevTools) na página inicial, em uma listagem e em um formulário.
- **Nenhuma rolagem horizontal da página.** Tabelas largas rolam **dentro do próprio contêiner** (`overflow-x: auto`) ou viram cards.
- Menu: barra completa no desktop; ícone de menu (`mat-menu` ou `mat-sidenav`) no celular.
- Usar `flex`/`grid` e unidades relativas; sem larguras fixas em `px` para contêineres.

### 4.4 Status: cor **e** texto

Nunca comunicar estado apenas por cor.

| Entidade | Valor | Cor sugerida | Ícone |
|---|---|---|---|
| Evento | Aberto / Encerrado / Cancelado | verde / cinza / vermelho | `event_available` / `event_busy` / `cancel` |
| Aposta | Pendente / Ganha / Perdida / Anulada | âmbar / verde / vermelho / cinza | `schedule` / `emoji_events` / `close` / `undo` |
| Transação | Depósito / Aposta / Prêmio / Estorno | verde / vermelho / verde / cinza | `add_card` / `casino` / `emoji_events` / `undo` |

### 4.5 Acessibilidade (RNF25, barema B3)

- Todo botão **só com ícone** tem `aria-label` (`aria-label="Editar evento"`).
- Todo campo tem rótulo (`<mat-label>`); imagens têm `alt`.
- Formulários e diálogos operáveis só com **Tab, Shift+Tab, setas e Enter**, com foco visível (não remover `outline`).
- Contraste legível entre texto e fundo (checar em webaim.org/resources/contrastchecker); **não usar texto dourado/amarelo sobre fundo branco**.
- Mensagens de erro de login usam `role="alert"`.

### 4.6 Tom dos textos

- Direto, no imperativo para ações ("Registrar aposta", "Depositar") e neutro para estados.
- **Jogo responsável**: o rodapé exibe "Sistema acadêmico com créditos fictícios. Não envolve dinheiro real." Evitar linguagem que incentive apostar ("ganhe agora", "não perca").

| Situação | Mensagem padrão |
|---|---|
| Sucesso ao salvar | `<Entidade> salvo(a) com sucesso` |
| Sucesso ao excluir | `<Entidade> removido(a) com sucesso` |
| Confirmação | `Deseja realmente excluir <nome>?` |
| Falha de rede | `Não foi possível conectar ao servidor. Tente novamente.` |
| Lista vazia | `Nenhum(a) <entidade> encontrado(a)` |
| Campo obrigatório | `Campo obrigatório` |

---

## 5. Git e colaboração (RNF30)

- Branch `main` sempre executável. Trabalho em branches curtas: `feat/uc06-registrar-aposta`, `fix/saldo-negativo`, `docs/readme`.
- Commits no padrão **Conventional Commits 1.0.0**: `tipo(escopo): descrição no imperativo`.

| Tipo | Uso |
|---|---|
| `feat` | nova funcionalidade |
| `fix` | correção de bug |
| `refactor` | mudança sem alterar comportamento |
| `docs` | README, este guia, comentários |
| `style` | formatação |
| `test` | testes e coleção do Thunder Client |
| `chore` | configuração, dependências |

Exemplos: `feat(evento): encerra evento e liquida apostas (UC07)`, `fix(aposta): impede saldo negativo em apostas simultâneas`.

- Cada integrante commita **com o próprio usuário** (o histórico ajuda na divisão interna de pontos).
- Commits pequenos, um assunto por commit. Nunca commitar `node_modules`, `target/`, `.env` nem senhas reais.
- Antes do *pull request*: compilar o backend (`mvn clean package`), rodar o frontend (`npm run start`) e passar pelo checklist da seção 8.

---

## 6. Documentação e entrega (RNF28, RNF29)

- `README.md`: tema, integrantes, tecnologias e versões, passo a passo para executar backend e frontend, dados de teste (usuários e saldos) e lista de endpoints com exemplo de JSON.
- Coleção do **Thunder Client** salva no repositório, cobrindo **todos** os endpoints, incluindo os casos de erro (404, 400, 409).
- Casos de uso e diagrama versionados em `docs/`.
- Este `estilos.md` na raiz do repositório.

---

## 7. Ferramentas que aplicam o guia automaticamente

### 7.1 `.editorconfig` (raiz do repositório)

```ini
root = true

[*]
charset = utf-8
end_of_line = lf
insert_final_newline = true
trim_trailing_whitespace = true
indent_style = space
indent_size = 2

[*.java]
indent_size = 4
max_line_length = 120

[*.md]
trim_trailing_whitespace = false
```

### 7.2 Backend: Spotless com google-java-format (estilo AOSP = 4 espaços)

No `pom.xml` (use a versão estável mais recente do plugin e do formatador):

```xml
<plugin>
  <groupId>com.diffplug.spotless</groupId>
  <artifactId>spotless-maven-plugin</artifactId>
  <!-- <version>: usar a última estável -->
  <configuration>
    <java>
      <googleJavaFormat>
        <style>AOSP</style>
      </googleJavaFormat>
      <removeUnusedImports/>
    </java>
  </configuration>
</plugin>
```

Comandos: `mvn spotless:check` (verifica) e `mvn spotless:apply` (corrige).

### 7.3 Frontend: ESLint + Prettier

```bash
ng add angular-eslint        # configura o ESLint do Angular
npm install --save-dev prettier
```

`.prettierrc`:

```json
{
  "printWidth": 100,
  "singleQuote": true
}
```

Scripts no `package.json`: `"lint": "ng lint"` e `"format": "prettier --write \"src/**/*.{ts,html,scss}\""`.

### 7.4 VS Code (`.vscode/settings.json`)

```json
{
  "editor.formatOnSave": true,
  "files.eol": "\n"
}
```

---

## 8. Checklist antes da apresentação (mapeado ao barema)

**Frontend**
- [ ] A1: pastas por funcionalidade + `shared`; todas as telas têm rota; `/eventos/edit/3` funciona ao recarregar.
- [ ] A2: fluxo principal (cadastrar, depositar, apostar) só pela interface; Cancelar/Voltar nos formulários.
- [ ] B1: tema único, sem texto provisório (`works!`, `teste`).
- [ ] B2: sem rolagem horizontal em 360, 768 e 1280 px.
- [ ] B3: `aria-label` nos botões de ícone; formulário operável pelo teclado.
- [ ] B4: spinner, snackbar, confirmação antes de excluir, `mat-error`, lista vazia e pipes.
- [ ] C1: HTTP só em services, URL em constante, verbos corretos, dados tipados.
- [ ] C2: listas e saldo atualizam sem F5; após F5 os dados permanecem.
- [ ] C3: mensagem de regra (409) vinda do backend; backend desligado não trava a tela.

**Backend**
- [ ] D1: pacotes separados; nenhum controller injeta repository.
- [ ] D2: nomes e sufixos corretos; endpoints no plural e sem verbos.
- [ ] D3: README executável, endpoints com JSON de exemplo, Javadoc nas regras.
- [ ] E1: todas as RF obrigatórias e RN01–RN05 verificadas **pela API** (Thunder Client).
- [ ] E2: `findById` com tratamento, filtros no banco, listagem paginada, DTOs.
- [ ] E3: `@RestControllerAdvice` e status certos (404, 400, 409), mensagens em português, sem stack trace.
- [ ] F1: relacionamentos JPA, enums, `nullable`/`unique`, carga inicial com 5 ou mais registros por entidade.
- [ ] F2: CRUD completo em 2 entidades; exclusão com dependentes tratada (409 ou exclusão lógica).
- [ ] F3: nenhuma SQL concatenada; `@Valid` e validação de id; `id`, `saldo` e `status` não editáveis pelo cliente; sem CORS aberto demais.

---

## Referências

- UNEB. *Avaliação IV – Especificação de Requisitos* (RF, RN e RNF) e *Barema da AV4*. Prof. Vagner Fonseca, 2026.2.
- FONSECA, V. *301 – Instalando e Configurando o Angular* (Angular + Spring). UNEB, material de aula.
- Google Java Style Guide: https://google.github.io/styleguide/javaguide.html
- google-java-format (estilo AOSP): https://github.com/google/google-java-format
- Guia de estilo do Angular: https://angular.dev/style-guide
- Angular Material (tema e componentes): https://material.angular.io
- Material Design 3: https://m3.material.io
- Conventional Commits 1.0.0: https://www.conventionalcommits.org
- W3C. *Web Content Accessibility Guidelines (WCAG) 2.2*: https://www.w3.org/TR/WCAG22/
- IETF. *RFC 9110 – HTTP Semantics* (códigos de status), 2022.
- Spotless (Maven): https://github.com/diffplug/spotless/tree/main/plugin-maven
