# Roteiro de Implementação – Sistema de Cassino Online

> AV4 · Linguagem de Programação III · UNEB · 2026.2 · Spring Boot + Angular
> Complementa: `casos_de_uso` (o quê), `modelo_er_cassino.png` (dados) e `estilos.md` (como escrever).
> Este roteiro diz **por onde começar** e **em que ordem avançar**.

**Legenda de status** (use a mesma no `TAREFAS.md`): `[ ]` não iniciada · `[⏳]` em andamento · `[✅]` concluída

**Trilhas** (úteis para dividir o trabalho): **[D]** banco · **[B]** backend · **[F]** frontend · **[T]** testes na API

---

## 1. Resumo: por onde começar

**Comece pelo UC04 – Manter Eventos**, depois de montar o "esqueleto andante" da Fase 0. Motivos:

1. É um CRUD simples, sem regra de saldo, então valida a arquitetura inteira (camadas, DTO, exceções, paginação, rotas, formulário, feedback) com pouco risco.
2. Tudo o que você aprender aqui é **copiado** nos demais CRUDs (UC05, UC03, UC02).
3. Evento e Apostador completam os **dois CRUDs obrigatórios** (RNF11) logo na Fase 3, deixando o critério F2 do barema garantido cedo.
4. O núcleo difícil (apostar, liquidar) só começa depois que a base está estável.

**Ordem em uma linha:**
`Fase 0 esqueleto` → `UC04 eventos` → `UC05 opções` → `UC03/UC02 apostadores` → `UC01 login (se houver)` → `UC16/UC09/UC10 carteira` → `UC15/UC06 apostar` → `UC07/UC08 encerrar e cancelar` → `UC11 histórico` → `desejáveis (UC12, UC14, UC13)` → `polimento`

---

## 2. Princípios de trabalho

1. **Fatia vertical**: cada caso de uso é entregue completo (banco, API, tela e teste), nunca "só o backend de tudo" para depois fazer as telas. Assim sempre existe algo demonstrável.
2. **Esqueleto andante primeiro**: uma versão mínima que atravessa todas as camadas (tela, API, banco) antes de qualquer funcionalidade (Cockburn, *walking skeleton*).
3. **Regra de negócio só vale no backend** (barema E1). A tela pode validar para ajudar o usuário, mas a API precisa rejeitar sozinha.
4. **Um caso de uso por vez, commits pequenos** (Conventional Commits, ver `estilos.md` §5).
5. **Teste na API antes da tela**: se o Thunder Client não passa, a tela não vai passar.

### O ciclo de cada caso de uso (repita em todas as fases)

| Passo | O que fazer | Trilha |
|---|---|---|
| 1 | Reler o caso de uso (fluxo principal, alternativos, exceções) e as RN | – |
| 2 | Criar/ajustar entidade, enum e `Repository` conforme o ER | D |
| 3 | Criar DTOs (`RequestDTO`/`ResponseDTO`) e `Mapper` | B |
| 4 | Implementar o `Service` com as regras (`@Transactional` quando mexer em saldo) | B |
| 5 | Criar o `Controller` (só recebe, valida e delega) e as exceções de domínio | B |
| 6 | Testar no Thunder Client: **sucesso + cada exceção do caso de uso** (404, 400, 409) | T |
| 7 | Criar `model`, `service` Angular (URL em constante) e rotas | F |
| 8 | Criar tela, formulário (Reactive Forms), diálogos, pipes e estado vazio | F |
| 9 | Conferir feedback (carregamento, sucesso/erro, confirmação) e 360/768/1280 px | F |
| 10 | Atualizar dados iniciais, README e a coleção do Thunder Client; commit; marcar a tarefa | – |

### Definição de pronto (vale para cada caso de uso)

- [ ] Todas as regras do caso de uso rejeitadas **pela API**, com status e mensagem em português corretos.
- [ ] Tela funciona pelo menu, sem digitar URL; lista e saldo atualizam sem F5; após F5 os dados permanecem.
- [ ] Nenhum controller acessa repository; nenhum campo controlado pelo sistema aceito do cliente.
- [ ] Requisições do caso de uso salvas na coleção do Thunder Client.
- [ ] Commit com mensagem padronizada e README atualizado (endpoints e JSON de exemplo).

---

## 3. Mapa de dependências

| Caso de uso | Depende de | Libera |
|---|---|---|
| UC04 Manter Eventos | esqueleto | UC05, UC06, UC07, UC08 |
| UC05 Manter Opções | UC04 | UC06 |
| UC03 Manter Apostadores / UC02 Cadastrar-se | esqueleto | UC09, UC06, UC11 |
| UC01 Autenticar | UC02/UC03 (usuários) | identidade da sessão em UC06, UC09, UC10, UC11 |
| UC16 Registrar Transação | UC02/UC03 | UC09, UC06, UC07, UC08 |
| UC09 Depositar · UC10 Extrato | UC16 | UC06 (saldo para apostar) |
| UC15 Validar Regras · UC06 Registrar Aposta | UC05, UC09, UC16 | UC07, UC11 |
| UC07 Encerrar · UC08 Cancelar | UC06, UC16 | UC11 completo, UC14 |
| UC11 Histórico | UC06 | – |
| UC12 Limite · UC14 Ranking · UC13 Múltipla | UC06 / UC07 | – |

---

## 4. Decisões que precisam estar fechadas antes da Fase 5

Anote as respostas no README (o enunciado deixa em aberto ou dá apenas exemplos).

- [ ] **D1.** Saldo inicial do apostador: 0,00 ou bônus fictício?
- [ ] **D2.** Haverá login (UC01)? Se **sim**, o apostador vem da sessão. Se **não**, documente a simplificação (ex.: "apostador ativo" escolhido no menu) e passe o id do apostador de forma explícita.
- [ ] **D3.** Valores mínimo e máximo de aposta (ex.: 1 a 1.000) e limite por depósito (ex.: 10.000).
- [ ] **D4.** Quais desejáveis (RF08, RF09, RF10) entram? Decida **depois** do núcleo funcionar.
- [ ] **D5.** Arredondamento do prêmio (sugestão: 2 casas, `RoundingMode.HALF_UP`).
- [ ] **D6.** Cancelamento de evento com apostas: confirmar que o estorno gera transação `ESTORNO` (RN04).

---

## 5. Fases

### Fase 0 – Preparação e esqueleto andante

**Objetivo:** provar que backend, banco, proxy e frontend conversam, antes de modelar tudo.

- [ ] **Repositório:** pastas `backend/`, `frontend/`, `docs/`; `.gitignore` (`target/`, `node_modules/`); `.editorconfig`; `estilos.md`; diagrama ER e casos de uso em `docs/`.
- [ ] **[B] Spring Initializr:** Spring Web, Spring Data JPA, Validation e H2. Deixe Spring Security para a Fase 4. Versões do JDK/Maven conforme o material 301.
- [ ] **[B] `application.properties`:** H2 em memória com console, `spring.jpa.show-sql=true`, `server.error.include-stacktrace=never`, `server.error.include-message=never`.
- [ ] **[F]** `ng new`, `ng add @angular/material`, `proxy.conf.js` e `npm run start` (RNF16).
- [ ] **[B]** Pacotes conforme `estilos.md` §2.2; `ErroResposta` (record) e `ApplicationControllerAdvice` vazio.
- [ ] **Esqueleto:** entidade `Evento` mínima, um `GET /api/eventos` e uma tabela no Angular listando uma linha criada por `CommandLineRunner`.
- [ ] **[T]** Primeira requisição salva no Thunder Client.
- [ ] **Revisar o ER em grupo** (`modelo_er_cassino.png`) e fechar as decisões D1 a D3.

**Pronto quando:** a linha criada no banco aparece na tela, a aba Network mostra 200 e o H2 console confirma o dado. Tudo commitado.

---

### Fase 1 – UC04 Manter Eventos (comece aqui)

**Cobre:** RF02 · RNF01–RNF03, RNF11, RNF12, RNF14, RNF17–RNF21 · barema A1, C1, D1, E3, F2.

- [ ] **[D]** `Evento` completo (participantes, modalidade, `dataHoraInicio`, `status` como enum `StatusEvento`).
- [ ] **[B]** `EventoRepository` com busca por status e modalidade (método derivado/JPQL); `EventoService` (listar paginado, `buscarPorId`, criar com status ABERTO, atualizar só campos editáveis, excluir); `EventoController`; `EventoRequestDTO`/`EventoResponseDTO`/`EventoMapper`.
- [ ] **[B]** Exceções: `RegistroNaoEncontradoException` (404) e tratamento de validação e de id inválido (400) no advice.
- [ ] **[F]** `eventos` (página), `eventos-lista` (apresentação), `evento-form` (novo e editar) com resolver; rotas `/eventos`, `/eventos/new`, `/eventos/edit/:id`; `ErrorDialog` e `ConfirmationDialog` em `shared`; paginação e filtro.
- [ ] **[T]** Criar, listar, buscar, editar, excluir; id `abc`, id `-1`, id inexistente (404); campo vazio (400); tentar enviar `status` no JSON e ver que é ignorado.

**Pronto quando:** CRUD completo funciona pela interface e pela API, com o recarregamento (F5) em `/eventos/edit/3` carregando o registro.

**Cuidado:** esta fase define o padrão de todas as outras. Acerte aqui (nomes, DTO, advice, feedback) antes de seguir.

---

### Fase 2 – UC05 Manter Opções de Aposta

**Cobre:** RF03 · RN05 · RNF07, RNF10 · barema E1, F1.

- [ ] **[D]** `OpcaoAposta` (`evento_id`, `descricao`, `odd` em `BigDecimal`); `@ManyToOne` para `Evento`, `@OneToMany(mappedBy)` no evento; restrição única (`evento_id`, `descricao`).
- [ ] **[B]** `OpcaoApostaService`: odd maior que 1,00 (RN05); só altera/remove com evento ABERTO; não remove opção com apostas. Endpoints `GET/POST /api/eventos/{eventoId}/opcoes` e `PUT/DELETE /api/opcoes/{id}`.
- [ ] **[F]** Tela de opções dentro do evento (`/eventos/:id/opcoes`), formulário com odd (pipe com 2 casas).
- [ ] **[T]** Odd 1,00 e 0,50 → 400; evento ENCERRADO → 409; evento inexistente → 404.

**Pronto quando:** é possível montar um evento com 3 opções (vitória A, empate, vitória B) pela tela.

---

### Fase 3 – UC03 Manter Apostadores e UC02 Cadastrar-se

**Cobre:** RF01 · RN01 · RNF11, RNF17, RNF20, RNF27 · barema F2 (segundo CRUD), E1.

- [ ] **[D]** `Apostador` (nome, e-mail único, `dataNascimento`, `saldo`, `versao` com `@Version`).
- [ ] **[B]** `ApostadorService`: idade de 18 anos ou mais (RN01, com `LocalDate` e `Period`); e-mail único (409); saldo definido pelo sistema e ignorado se vier no JSON (RNF27); exclusão com dependentes bloqueada (409) ou exclusão lógica.
- [ ] **[F]** `apostadores`, `apostador-form`, tela de cadastro público; erros por campo.
- [ ] **[T]** Menor de 18 → 409; e-mail duplicado → 409; `saldo: 999999` no corpo → ignorado; excluir apostador com apostas → 409.

**Checkpoint (marco):** Evento e Apostador com CRUD completo = **RNF11 e F2 cobertos**. Faça uma demonstração interna.

---

### Fase 4 – UC01 Autenticar (se a decisão D2 for "haverá login")

**Cobre:** complementar (material 301, Controle de Sessão) · RNF16, RNF19, RNF27.

Fazer **antes** das funcionalidades de dinheiro, porque UC09, UC10, UC06 e UC11 usam o apostador da sessão. Se o grupo não quiser login, **pule esta fase** e documente a simplificação.

- [ ] **[B]** Dependência Spring Security; `AppUser` (`apostador_id` opcional, `role`), `AppUserRepository`, `AppUserDetailsService`, `SecurityConfig` (formLogin em `/api/auth/login`, logout, 401 sem redirecionamento, sessão de 30 min, CSRF para SPA), `AuthController` (`/csrf`, `/me`). Senhas com hash.
- [ ] **[B]** Carga inicial com um `admin` e apostadores de teste, cada um com `AppUser`.
- [ ] **[F]** `login`, `AuthService`, `authGuard`, `authInterceptor`, menu do usuário e Sair; rotas protegidas com `canActivate`.
- [ ] **[T]** Reconfigurar o Thunder Client (CSRF e cookie de sessão) e **reexecutar as coleções das Fases 1 a 3**.

**Cuidado:** ao ligar o Security, **todas** as chamadas anteriores passam a exigir sessão. Reserve tempo para ajustar CSRF e proxy.

---

### Fase 5 – Carteira: UC16 Registrar Transação, UC09 Depositar, UC10 Extrato

**Cobre:** RF06 · RN02 · RNF10, RNF14, RNF24.

- [ ] **[D]** `Transacao` (`tipo` enum `TipoTransacao`, `valor`, `saldoApos`, `dataHora`, `aposta_id` opcional).
- [ ] **[B]** `CarteiraService.registrarTransacao(...)` (UC16): débito/crédito do saldo e gravação da transação **na mesma transação de banco** (`@Transactional`); nunca deixa o saldo negativo. Reaproveitado por UC09, UC06, UC07 e UC08.
- [ ] **[B]** `POST /api/apostadores/{id}/depositos` (valor positivo, limite por depósito) e `GET /api/apostadores/{id}/transacoes` (paginado, filtro por tipo e período).
- [ ] **[F]** Tela da carteira (saldo e botão Depositar), extrato com pipes de data e créditos; saldo no cabeçalho atualizando após o depósito.
- [ ] **[T]** Depósito 0 e negativo → 400; depósito acima do limite → 400/409; extrato de outro apostador → 403.

**Pronto quando:** depositar aumenta o saldo e aparece no extrato com o `saldoApos` correto.

---

### Fase 6 – Apostar: UC15 Validar Regras e UC06 Registrar Aposta

**Cobre:** RF04 · RN02, RN03, RN05, RN04 (odd gravada) · barema E1, E3.

- [ ] **[D]** `Aposta` (`valor`, `oddRegistrada`, `premio` nulo, `status` enum `StatusAposta`, `dataHora`), relacionada a `Apostador` e `OpcaoAposta`.
- [ ] **[B]** `ValidadorApostaService` (UC15): valor entre mínimo e máximo (RN05), odd maior que 1,00, evento ABERTO e com início futuro (RN03), saldo suficiente (RN02). Exceções de domínio → 409/400.
- [ ] **[B]** `ApostaService.registrar` (`@Transactional`): valida, grava a odd vigente, status PENDENTE, debita via UC16 (tipo APOSTA). O apostador vem da sessão, não do JSON.
- [ ] **[F]** Lista de eventos abertos → opções e odds → campo valor com **retorno potencial (valor × odd)** calculado antes de confirmar → confirmação → saldo atualizado.
- [ ] **[T]** Saldo insuficiente → 409; evento ENCERRADO ou já iniciado → 409; valor 0, 0,50 e 1.001 → 400; opção inexistente → 404; mudar a odd da opção depois e conferir que a aposta antiga mantém a odd.
- [ ] **[T]** Teste de service (JUnit 5 + Mockito) para a validação e para o débito.

**Pronto quando:** apostar reduz o saldo, cria a transação APOSTA e a aposta aparece como PENDENTE.

**Cuidado:** concorrência. Duas apostas simultâneas não podem deixar o saldo negativo; use `@Transactional` e `@Version` em `Apostador`.

---

### Fase 7 – Núcleo transacional: UC07 Encerrar Evento e UC08 Cancelar Evento

**Cobre:** RF05 · RN04 · barema E1 (maior peso), E3.

- [ ] **[B]** `LiquidacaoService.encerrar(eventoId, opcaoVencedoraId)` em **uma única transação**: confere evento ABERTO e opção do evento; busca no banco as apostas PENDENTES; para cada uma, GANHA (prêmio = `valor × oddRegistrada`, crédito PREMIO via UC16) ou PERDIDA (nada); evento ENCERRADO. Resumo na resposta (ganhas, perdidas, total pago).
- [ ] **[B]** `LiquidacaoService.cancelar(eventoId)`: apostas PENDENTES → ANULADA com estorno (ESTORNO via UC16); evento CANCELADO.
- [ ] **[B]** Endpoints `POST /api/eventos/{id}/encerramento` e `POST /api/eventos/{id}/cancelamento`.
- [ ] **[F]** Botões Encerrar e Cancelar com diálogo de confirmação (mostrando quantas apostas pendentes), escolha da opção vencedora e exibição do resumo.
- [ ] **[T]** Encerrar duas vezes → 409 (RN04: sem dupla liquidação); opção de outro evento → 400/409; cancelar evento já encerrado → 409; **falha no meio da liquidação** (simule uma exceção) → nada é alterado (rollback).
- [ ] **[T]** Testes de service cobrindo: ganha, perdida, evento sem apostas, cancelamento com estorno e dupla liquidação.

**Pronto quando:** com 3 apostas (2 na vencedora, 1 em outra), os saldos, as transações PREMIO e os status ficam corretos, e repetir a operação é bloqueado.

**Cuidado:** arredondamento do prêmio (decisão D5) e o ponto único de verdade do status (só aposta PENDENTE é liquidada).

---

### Fase 8 – Histórico e desejáveis

**UC11 Consultar Histórico** (obrigatório, RF07) e depois, na ordem de menor esforço:

- [ ] **UC11 [B][F]:** `GET /api/apostas?status=&page=`; tabela com evento, opção, odd registrada, valor, prêmio, status (cor **e** texto/ícone) e filtro por status.
- [ ] **UC12 Definir Limite Diário (RF08):** campo `limite_diario` no apostador, `PUT /api/apostadores/{id}/limite-diario`, e a soma apostada no dia conferida no UC15 (409 ao exceder).
- [ ] **UC14 Ranking (RF10):** consulta agregada no banco (JPQL com `GROUP BY`), lucro = prêmios menos valores apostados em apostas GANHA/PERDIDA no período.
- [ ] **UC13 Aposta Múltipla (RF09):** só se sobrar tempo; muda o modelo (`ApostaSelecao`) e a liquidação. Decida antes como tratar seleção de evento cancelado.

---

### Fase 9 – Polimento e ensaio da apresentação

- [ ] **Responsivo:** 360, 768 e 1280 px na inicial, em uma listagem e em um formulário (B2).
- [ ] **Acessibilidade:** `aria-label` nos botões de ícone, rótulos, teclado e foco (B3).
- [ ] **Visual:** sem texto provisório (`works!`, `teste`); tema único (B1).
- [ ] **Erros:** backend desligado não trava a tela; mensagem de regra vem do backend (C3).
- [ ] **Dados iniciais** que demonstram todos os RF e RN, incluindo casos que violam regras (RNF08): evento já encerrado, evento já iniciado, apostador com saldo baixo, apostador quase com 18 anos.
- [ ] **Documentação:** README completo, coleção do Thunder Client cobrindo todos os endpoints, `docs/` com casos de uso, ER e este roteiro (D3).
- [ ] **Checklist final** do `estilos.md` §8 (critérios A1 a F3).
- [ ] **Ensaio** da demonstração (seção 6) com cronômetro e plano B caso algo falhe.

---

## 6. Roteiro sugerido para a demonstração

1. Login como `admin` (ou apostador, se não houver UC01).
2. Criar um evento com 3 opções e odds (UC04, UC05).
3. Tentar cadastrar um apostador menor de 18 anos → mensagem da RN01; cadastrar um maior (UC02).
4. Depositar créditos e abrir o extrato (UC09, UC10).
5. Apostar valor acima do saldo → mensagem do backend (RN02); apostar corretamente vendo o retorno potencial (UC06).
6. Tentar apostar no evento já encerrado ou já iniciado → bloqueio (RN03).
7. Encerrar o evento com uma opção vencedora → ver prêmios, status Ganha/Perdida, extrato e histórico (UC07, UC11).
8. Tentar encerrar de novo → 409 (sem dupla liquidação).
9. Cancelar outro evento com apostas → apostas Anuladas e estornos (UC08).
10. **Pela API (Thunder Client):** id `abc` → 400; id inexistente → 404; campo obrigatório vazio → 400; `PUT` com `saldo` alterado → ignorado (RNF27); regra violada → 409.
11. F5 e mostrar que os dados permanecem; redimensionar a janela para 360, 768 e 1280 px.
12. Mostrar a estrutura de pacotes, um controller e um service (separação de camadas).

---

## 7. Riscos e como evitá-los

| Risco | Como evitar |
|---|---|
| Saldo negativo com apostas simultâneas | `@Transactional` + `@Version` em `Apostador`; teste de service |
| Liquidação pela metade | Uma única transação; teste simulando falha |
| Prêmio com centavos errados | `BigDecimal` em tudo; decidir o arredondamento (D5) |
| Início da apresentação falha por dado ausente | Carga inicial rodando em todo start; ensaio em máquina limpa |
| Segurança quebra tudo no final | Fase 4 antes do dinheiro; reexecutar coleções após ligar |
| Regra só no frontend | Toda RN testada pelo Thunder Client |
| Hora do evento em fuso diferente | Usar `LocalDateTime` do servidor para RN03 e documentar |
| Escopo estoura | Núcleo primeiro; desejáveis só após o marco da Fase 7 |

---

## Referências

- UNEB. *Avaliação IV – Especificação de Requisitos* e *Barema da AV4*. Prof. Vagner Fonseca, 2026.2.
- FONSECA, V. *301 – Instalando e Configurando o Angular* (Angular + Spring). UNEB, material de aula.
- COCKBURN, A. *Crystal Clear: A Human-Powered Methodology for Small Teams*. Addison-Wesley, 2004 (conceito de *walking skeleton*).
- Spring Framework Reference – *Transaction Management* (`@Transactional`): https://docs.spring.io/spring-framework/reference/
- Jakarta Persistence – bloqueio otimista com `@Version`: https://jakarta.ee/specifications/persistence/
- Spring Boot Reference – *Testing*: https://docs.spring.io/spring-boot/reference/testing/
- JUnit 5 User Guide: https://junit.org/junit5/docs/current/user-guide/
- Angular – documentação oficial (roteamento, formulários reativos, HttpClient): https://angular.dev
- Thunder Client (extensão do VS Code): https://www.thunderclient.com
- Conventional Commits 1.0.0: https://www.conventionalcommits.org
