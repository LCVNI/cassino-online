# Roteiro de Frontend – Sistema de Cassino Online

> AV4 · Linguagem de Programação III · UNEB · 2026.2 · Angular + Angular Material
> Parte do [`roteiro_implementacao.md`](./roteiro_implementacao.md) (guia geral, decisões D1–D6, tabela de integração e demonstração).
> Veja também: [`roteiro_backend.md`](./roteiro_backend.md) · [`estilos.md`](./estilos.md) · [`TAREFAS.md`](./TAREFAS.md).

**Legenda de status:** `[ ]` não iniciada · `[⏳]` em andamento · `[✅]` concluída

**Trilha deste arquivo:** **[F]** frontend

> **Lembrete (barema E1):** regra de negócio só vale no backend. A tela deve validar para ajudar o usuário, mas a API precisa rejeitar sozinha e a interface deve exibir a mensagem específica retornada pelo servidor.

---

## Ciclo do Frontend em cada fase

1. Reler o caso de uso e as RN; **fechar o contrato com o Backend** (URLs, JSON de `RequestDTO`/`ResponseDTO` e códigos `400`/`404`/`409`) logo no início da fase.
2. Criar `model` (interfaces), `service` Angular (URL em constante) e rotas — é possível avançar com dados mockados temporários enquanto o endpoint sobe.
3. Criar tela, formulário (Reactive Forms), diálogos, pipes e estado vazio.
4. Integrar com a API real assim que o Backend concluir os testes no Thunder Client; conferir feedback (carregamento, sucesso/erro, confirmação), atualização sem F5 e responsividade (360/768/1280 px).
5. Fazer commit e marcar as tarefas.

---

## Fase 0 – Preparação e esqueleto andante

**Objetivo:** provar que o Angular conversa com o backend via proxy antes de modelar todas as telas. *(Ver tarefas conjuntas da Fase 0 em `roteiro_implementacao.md`.)*

- [ ] **[F]** `ng new`, `ng add @angular/material`, `proxy.conf.js` e `npm run start` (RNF16).
- [ ] **[F] Esqueleto:** tabela no Angular listando a linha retornada por `GET /api/eventos`.

**Pronto (Front):** a linha criada no banco aparece na tela e a aba Network mostra status 200 passando pelo proxy.

---

## Fase 1 – UC04 Manter Eventos *(comece aqui)*

**Cobre:** RF02 · RNF01, RNF11, RNF15, RNF20–RNF21 · barema A1, C1, D1, F2.

**Contrato esperado do Backend:** `EventoRequestDTO`/`EventoResponseDTO`, `PageDTO`, `ErroResposta` e CRUD em `/api/eventos` (com paginação e filtro por status/modalidade).

- [ ] **[F]** Criar `model`, `service` (URL em constante) e rotas `/eventos`, `/eventos/new`, `/eventos/edit/:id` com resolver.
- [ ] **[F]** Criar `eventos` (página), `eventos-lista` (apresentação) e `evento-form` (novo e editar).
- [ ] **[F]** Criar `ErrorDialog` e `ConfirmationDialog` em `shared`; adicionar paginação e filtro.

**Pronto (Front):** CRUD completo funciona pelo menu (sem digitar URL), lista atualiza sem F5 e recarregar (F5) em `/eventos/edit/3` carrega o registro.

> **Cuidado:** esta fase define o padrão de todas as outras. Acerte aqui (nomes, componentes compartilhados, feedback e tratamento de erro) antes de seguir.

---

## Fase 2 – UC05 Manter Opções de Aposta

**Cobre:** RF03 · RN05 · barema F1.

**Contrato esperado do Backend:** `GET/POST /api/eventos/{eventoId}/opcoes` e `PUT/DELETE /api/opcoes/{id}`.

- [ ] **[F]** Tela de opções dentro do evento (`/eventos/:id/opcoes`), formulário com odd (pipe com 2 casas).

**Pronto (Front):** é possível montar, editar e remover opções de um evento (ex.: vitória A, empate, vitória B) pela tela.

---

## Fase 3 – UC03 Manter Apostadores e UC02 Cadastrar-se

**Cobre:** RF01 · RN01 · RNF11, RNF20 · barema F2 (segundo CRUD).

**Contrato esperado do Backend:** CRUD em `/api/apostadores` (sem `saldo` no envio) e erros de validação/409 em português.

- [ ] **[F]** `apostadores`, `apostador-form`, tela de cadastro público; exibição de erros por campo.

**Checkpoint (marco):** junto com o Backend, Evento e Apostador com CRUD completo = **RNF11 e F2 cobertos**.

---

## Fase 4 – UC01 Autenticar *(se a decisão D2 for "haverá login")*

**Cobre:** complementar (material 301, Controle de Sessão) · RNF16, RNF19.

Se o grupo não quiser login, **pule esta fase** e implemente a simplificação acordada em D2 (ex.: seletor de "apostador ativo" no menu).

**Contrato esperado do Backend:** `POST /api/auth/login`, logout, `/api/auth/csrf`, `/api/auth/me`, sessão por cookie e CSRF para SPA.

- [ ] **[F]** `login`, `AuthService`, `authGuard`, `authInterceptor`, menu do usuário e Sair; rotas protegidas com `canActivate`.

> **Cuidado:** ao ligar o Security, **todas** as chamadas anteriores passam a exigir sessão. Teste o envio de cookie/CSRF via proxy em todas as telas já feitas.

---

## Fase 5 – Carteira: UC09 Depositar e UC10 Extrato

**Cobre:** RF06 · RN02 · RNF24.

**Contrato esperado do Backend:** `POST /api/apostadores/{id}/depositos` e `GET /api/apostadores/{id}/transacoes` (paginado, filtro por tipo e período, com `saldoApos`).

- [ ] **[F]** Tela da carteira (saldo e botão Depositar) e extrato com pipes de data e créditos.
- [ ] **[F]** Saldo no cabeçalho atualizando automaticamente após o depósito (sem F5).

**Pronto (Front):** depositar aumenta o saldo exibido e aparece no extrato com o `saldoApos` correto.

---

## Fase 6 – Apostar: UC15 Validar Regras e UC06 Registrar Aposta

**Cobre:** RF04 · RN02, RN03, RN05 · barema C3.

**Contrato esperado do Backend:** `POST /api/apostas` (apostador vindo da sessão, se D2 = sim) e mensagens claras para 400/404/409.

- [ ] **[F]** Lista de eventos abertos → opções e odds → campo valor com **retorno potencial (`valor × odd`)** calculado antes de confirmar → confirmação → saldo atualizado.

**Pronto (Front):** apostar reduz o saldo na tela, exibe feedback claro e mostra as mensagens do backend quando alguma regra é violada.

---

## Fase 7 – Núcleo transacional: UC07 Encerrar Evento e UC08 Cancelar Evento

**Cobre:** RF05 · RN04 · barema B4, C3.

**Contrato esperado do Backend:** `POST /api/eventos/{id}/encerramento` (com `opcaoVencedoraId` e resumo na resposta: ganhas, perdidas, total pago) e `POST /api/eventos/{id}/cancelamento`.

- [ ] **[F]** Botões Encerrar e Cancelar com diálogo de confirmação (mostrando quantas apostas pendentes), escolha da opção vencedora e exibição do resumo.

**Pronto (Front):** após encerrar ou cancelar, o status do evento atualiza na tela e o resumo da liquidação é exibido.

---

## Fase 8 – Histórico e desejáveis

**UC11 Consultar Histórico** (obrigatório, RF07) e depois as telas dos desejáveis aprovados em D4:

- [ ] **[F] UC11:** tabela consumindo `GET /api/apostas?status=&page=` com evento, opção, odd registrada, valor, prêmio, status (cor **e** texto/ícone) e filtro por status.
- [ ] **[F] UC12 Limite Diário (RF08):** configuração do limite diário do apostador *(se aprovado em D4)*.
- [ ] **[F] UC14 Ranking (RF10):** listagem do ranking por lucro no período *(se aprovado em D4)*.
- [ ] **[F] UC13 Aposta Múltipla (RF09):** montagem e acompanhamento de múltipla *(só se sobrar tempo e aprovado em D4)*.

---

## Fase 9 – Polimento

*(Ver tarefas conjuntas de documentação, checklist `estilos.md` §8 e ensaio em `roteiro_implementacao.md`.)*

- [ ] **[F] Responsivo:** 360, 768 e 1280 px na inicial, em uma listagem e em um formulário (B2).
- [ ] **[F] Acessibilidade:** `aria-label` nos botões de ícone, rótulos, teclado e foco (B3).
- [ ] **[F] Visual:** sem texto provisório (`works!`, `teste`); tema único (B1).
- [ ] **[F] Erros:** backend desligado não trava a tela; mensagem de regra vem do backend (C3).
