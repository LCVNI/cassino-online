# Roteiro de Backend e Banco – Sistema de Cassino Online

> AV4 · Linguagem de Programação III · UNEB · 2026.2 · Spring Boot + JPA/Hibernate
> Parte do [`roteiro_implementacao.md`](./roteiro_implementacao.md) (guia geral, decisões D1–D6, tabela de integração e demonstração).
> Veja também: [`roteiro_frontend.md`](./roteiro_frontend.md) · [`estilos.md`](./estilos.md) · [`TAREFAS.md`](./TAREFAS.md).

**Legenda de status:** `[ ]` não iniciada · `[⏳]` em andamento · `[✅]` concluída

**Trilhas deste arquivo:** **[D]** banco (entidades JPA, enums, relacionamentos e carga inicial) · **[B]** backend (repository, DTO/mapper, service, controller, exceções) · **[T]** testes na API e unitários

> **Nota sobre `[D]`:** a camada de banco fica neste arquivo porque as entidades JPA/Hibernate e a carga inicial (`CommandLineRunner`) vivem em `backend/`. Se uma pessoa específica cuidar da modelagem, ela deve assumir os itens `[D]` antes dos `[B]` de cada fase.

---

## Ciclo do Backend em cada fase

1. Reler o caso de uso e as RN; **fechar o contrato com o Frontend** (URLs, JSON de `RequestDTO`/`ResponseDTO` e códigos `400`/`404`/`409`) logo no início da fase.
2. Implementar entidade, enum e `Repository` conforme `er_cassino_online.png` (`[D]`).
3. Implementar DTOs (`RequestDTO`/`ResponseDTO`), `Mapper`, `Service` (com `@Transactional` quando mexer em saldo) e `Controller` (`[B]`).
4. Testar no Thunder Client **sucesso + todas as exceções do caso de uso** (`[T]`) antes de liberar a integração para o Frontend.
5. Atualizar a carga inicial, a coleção do Thunder Client e o README (endpoints e JSON de exemplo); fazer commit.

---

## Fase 0 – Preparação e esqueleto andante

**Objetivo:** provar que backend, banco e H2 console funcionam e expor o primeiro endpoint para o Frontend. *(Ver tarefas conjuntas da Fase 0 em `roteiro_implementacao.md`.)*

- [✅] **[B] Spring Initializr:** Spring Web, Spring Data JPA, Validation e H2. Deixe Spring Security para a Fase 4. Versões do JDK/Maven conforme o material 301.
- [✅] **[B] `application.properties`:** H2 em memória com console, `spring.jpa.show-sql=true`, `server.error.include-stacktrace=never`, `server.error.include-message=never`.
- [✅] **[B]** Pacotes conforme `estilos.md` §2.2; `ErroResposta` (record) e `ApplicationControllerAdvice` vazio.
- [✅] **[D][B] Esqueleto:** entidade `Evento` mínima, um `GET /api/eventos` e uma linha criada por `CommandLineRunner`.
- [✅] **[T]** Primeira requisição salva no Thunder Client.

**Pronto (Back):** `GET /api/eventos` retorna 200 com o registro criado pelo `CommandLineRunner`, confirmado no H2 console.

---

## Fase 1 – UC04 Manter Eventos *(comece aqui)*

**Cobre:** RF02 · RNF01–RNF03, RNF12, RNF14, RNF17–RNF19 · barema A1, C1, D1, E3, F2.

- [✅] **[D]** `Evento` completo (participantes, modalidade, `dataHoraInicio`, `status` como enum `StatusEvento`).
- [✅] **[B]** `EventoRepository` com busca por status e modalidade (método derivado/JPQL); `EventoService` (listar paginado, `buscarPorId`, criar com status `ABERTO`, atualizar só campos editáveis, excluir); `EventoController`; `EventoRequestDTO`/`EventoResponseDTO`/`EventoMapper`.
- [✅] **[B]** Exceções: `RegistroNaoEncontradoException` (404) e tratamento de validação e de id inválido (400) no advice.
- [✅] **[T]** Criar, listar, buscar, editar, excluir; id `abc`, id `-1`, id inexistente (404); campo vazio (400); tentar enviar `status` no JSON e ver que é ignorado.

**Pronto (Back):** CRUD completo passando no Thunder Client com `PageDTO` e erros padronizados em português.

> **Cuidado:** esta fase define o padrão de todas as outras. Acerte aqui (nomes, DTO, advice, paginação) antes de seguir.

---

## Fase 2 – UC05 Manter Opções de Aposta

**Cobre:** RF03 · RN05 · RNF07, RNF10 · barema E1, F1.

- [✅] **[D]** `OpcaoAposta` (`evento_id`, `descricao`, `odd` em `BigDecimal`); `@ManyToOne` para `Evento`, `@OneToMany(mappedBy)` no evento; restrição única (`evento_id`, `descricao`).
- [✅] **[B]** `OpcaoApostaService`: odd maior que 1,00 (RN05); só altera/remove com evento `ABERTO`; não remove opção com apostas. Endpoints `GET/POST /api/eventos/{eventoId}/opcoes` e `PUT/DELETE /api/opcoes/{id}`.
- [✅] **[T]** Odd `1,00` e `0,50` → 400; evento `ENCERRADO` → 409; evento inexistente → 404.

**Pronto (Back):** endpoints aninhados e diretos funcionando e rejeitando odd inválida, evento encerrado e exclusão com apostas.

---

## Fase 3 – UC03 Manter Apostadores e UC02 Cadastrar-se

**Cobre:** RF01 · RN01 · RNF17, RNF27 · barema F2 (segundo CRUD), E1.

- [✅] **[D]** `Apostador` (nome, e-mail único, `dataNascimento`, `saldo`, `versao` com `@Version`).
- [✅] **[B]** `ApostadorService`: idade de 18 anos ou mais (RN01, com `LocalDate` e `Period`); e-mail único (409); saldo definido pelo sistema e ignorado se vier no JSON (RNF27); exclusão com dependentes bloqueada (409) ou exclusão lógica.
- [✅] **[T]** Menor de 18 → 409; e-mail duplicado → 409; `saldo: 999999` no corpo → ignorado; excluir apostador com apostas → 409.

**Checkpoint (marco):** junto com o Frontend, Evento e Apostador com CRUD completo = **RNF11 e F2 cobertos**.

---

## Fase 4 – UC01 Autenticar *(se a decisão D2 for "haverá login")*

**Cobre:** complementar (material 301, Controle de Sessão) · RNF16, RNF19, RNF27.

Fazer **antes** das funcionalidades de dinheiro, porque UC09, UC10, UC06 e UC11 usam o apostador da sessão. Se o grupo não quiser login, **pule esta fase** e documente a simplificação.

- [✅] **[B]** Dependência Spring Security; `AppUser` (`apostador_id` opcional, `role`), `AppUserRepository`, `AppUserDetailsService`, `SecurityConfig` (`formLogin` em `/api/auth/login`, logout, 401 sem redirecionamento, sessão de 30 min, CSRF para SPA), `AuthController` (`/csrf`, `/me`). Senhas com hash.
- [✅] **[D]** Carga inicial com um `admin` e apostadores de teste, cada um com `AppUser`.
- [✅] **[T]** Reconfigurar o Thunder Client (CSRF e cookie de sessão) e **reexecutar as coleções das Fases 1 a 3**.

> **Cuidado:** ao ligar o Security, **todas** as chamadas anteriores passam a exigir sessão. Alinhe CSRF e cookie com o Frontend antes de avançar.

---

## Fase 5 – Carteira: UC16 Registrar Transação, UC09 Depositar, UC10 Extrato

**Cobre:** RF06 · RN02 · RNF10, RNF14.

- [✅] **[D]** `Transacao` (`tipo` enum `TipoTransacao`, `valor`, `saldoApos`, `dataHora`, `aposta_id` opcional).
- [✅] **[B]** `CarteiraService.registrarTransacao(...)` (UC16): débito/crédito do saldo e gravação da transação **na mesma transação de banco** (`@Transactional`); nunca deixa o saldo negativo. Reaproveitado por UC09, UC06, UC07 e UC08.
- [✅] **[B]** `POST /api/apostadores/{id}/depositos` (valor positivo, limite por depósito) e `GET /api/apostadores/{id}/transacoes` (paginado, filtro por tipo e período).
- [✅] **[T]** Depósito `0` e negativo → 400; depósito acima do limite → 400/409; extrato de outro apostador → 403.

**Pronto (Back):** depósito atualiza o saldo e gera transação com `saldoApos` consistente na mesma transação.

---

## Fase 6 – Apostar: UC15 Validar Regras e UC06 Registrar Aposta

**Cobre:** RF04 · RN02, RN03, RN05, RN04 (odd gravada) · barema E1, E3.

- [ ] **[D]** `Aposta` (`valor`, `oddRegistrada`, `premio` nulo, `status` enum `StatusAposta`, `dataHora`), relacionada a `Apostador` e `OpcaoAposta`.
- [ ] **[B]** `ValidadorApostaService` (UC15): valor entre mínimo e máximo (RN05), odd maior que 1,00, evento `ABERTO` e com início futuro (RN03), saldo suficiente (RN02). Exceções de domínio → 409/400.
- [ ] **[B]** `ApostaService.registrar` (`@Transactional`): valida, grava a odd vigente, status `PENDENTE`, debita via UC16 (tipo `APOSTA`). O apostador vem da sessão, não do JSON *(se D2 = sim)*.
- [ ] **[T]** Saldo insuficiente → 409; evento `ENCERRADO` ou já iniciado → 409; valor `0`, `0,50` e `1.001` → 400; opção inexistente → 404; mudar a odd da opção depois e conferir que a aposta antiga mantém a odd.
- [ ] **[T]** Teste de service (JUnit 5 + Mockito) para a validação e para o débito.

**Pronto (Back):** aposta debita o saldo, registra transação `APOSTA`, grava `oddRegistrada` e passa nos testes de regra.

> **Cuidado:** concorrência. Duas apostas simultâneas não podem deixar o saldo negativo; use `@Transactional` e `@Version` em `Apostador`.

---

## Fase 7 – Núcleo transacional: UC07 Encerrar Evento e UC08 Cancelar Evento

**Cobre:** RF05 · RN04 · barema E1 (maior peso), E3.

- [ ] **[B]** `LiquidacaoService.encerrar(eventoId, opcaoVencedoraId)` em **uma única transação**: confere evento `ABERTO` e opção do evento; busca no banco as apostas `PENDENTE`; para cada uma, `GANHA` (prêmio = `valor × oddRegistrada`, crédito `PREMIO` via UC16) ou `PERDIDA` (nada); evento `ENCERRADO`. Resumo na resposta (ganhas, perdidas, total pago).
- [ ] **[B]** `LiquidacaoService.cancelar(eventoId)`: apostas `PENDENTE` → `ANULADA` com estorno (`ESTORNO` via UC16); evento `CANCELADO`.
- [ ] **[B]** Endpoints `POST /api/eventos/{id}/encerramento` e `POST /api/eventos/{id}/cancelamento`.
- [ ] **[T]** Encerrar duas vezes → 409 (RN04: sem dupla liquidação); opção de outro evento → 400/409; cancelar evento já encerrado → 409; **falha no meio da liquidação** (simule uma exceção) → nada é alterado (rollback).
- [ ] **[T]** Testes de service cobrindo: ganha, perdida, evento sem apostas, cancelamento com estorno e dupla liquidação.

**Pronto (Back):** liquidação e cancelamento atômicos, com rollback comprovado e bloqueio de repetição (409).

> **Cuidado:** arredondamento do prêmio (decisão D5) e ponto único de verdade do status (só aposta `PENDENTE` é liquidada).

---

## Fase 8 – Histórico e desejáveis

**UC11 Consultar Histórico** (obrigatório, RF07) e depois os desejáveis aprovados em D4, na ordem de menor esforço:

- [ ] **[B] UC11:** `GET /api/apostas?status=&page=`.
- [ ] **[D][B] UC12 Definir Limite Diário (RF08):** campo `limite_diario` no apostador, `PUT /api/apostadores/{id}/limite-diario`, e a soma apostada no dia conferida no UC15 (409 ao exceder).
- [ ] **[B] UC14 Ranking (RF10):** consulta agregada no banco (JPQL com `GROUP BY`), lucro = prêmios menos valores apostados em apostas `GANHA`/`PERDIDA` no período.
- [ ] **[D][B] UC13 Aposta Múltipla (RF09):** só se sobrar tempo; muda o modelo (`ApostaSelecao`) e a liquidação. Decida antes como tratar seleção de evento cancelado.

---

## Fase 9 – Polimento

*(Ver tarefas conjuntas de documentação, checklist `estilos.md` §8 e ensaio em `roteiro_implementacao.md`.)*

- [ ] **[D] Dados iniciais** que demonstram todos os RF e RN, incluindo casos que violam regras (RNF08): evento já encerrado, evento já iniciado, apostador com saldo baixo, apostador quase com 18 anos.
- [ ] **[T] Coleção do Thunder Client** cobrindo todos os endpoints, sucessos e principais erros (400, 404, 409).
