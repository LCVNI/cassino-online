# `docs/thunder-client/`

Coleção versionada do Thunder Client cobrindo todos os endpoints da API para testes manuais.

## Arquivo da coleção

- [`cassino-api.json`](./cassino-api.json): coleção exportável no formato Thunder Client (`v1.2`), organizada nas pastas:
  - **00 — Auth Setup (Pré-Fases)**: `GET /api/auth/csrf` (captura `{{csrfToken}}`) → `POST /api/auth/login` (`admin` / `admin123` via `application/x-www-form-urlencoded`) → `GET /api/auth/csrf` (atualiza `{{csrfToken}}` após a rotação do login)
  - **Fase 0 — Esqueleto**: `GET /api/eventos`
  - **Fase 1 — Eventos (Sucesso)**: listagem paginada, filtros por `status` e `modalidade`, busca por `id`, criação (`POST`), criação enviando `status` no corpo (ignorado, retornando `ABERTO`), edição (`PUT`) e exclusão (`DELETE` do evento `2`)
  - **Fase 1 — Eventos (Erros 400 / 404 / 409)**: `id` inválido (`abc` → 400), `id` negativo (`-1` → 404), `id` inexistente (`99999` → 404), paginação inválida (`400`), campos inválidos/vazios (`400`) e edição/exclusão de evento `ENCERRADO` (`409`)
  - **Fase 2 — Opções de Aposta (Sucesso)**: listagem de opções nos eventos `1` e `3` (`ABERTO`), criação (`POST`) no evento `1` e criação dedicada no evento `3` (capturando `{{opcaoCriadaId}}` via `Set Env Var`), edição (`PUT /api/opcoes/{{opcaoCriadaId}}`) e exclusão (`DELETE /api/opcoes/{{opcaoCriadaId}}`)
  - **Fase 2 — Opções de Aposta (Erros 400 / 404 / 409)**: `eventoId`/`id` inválido (`abc` → 400) ou inexistente (`99999` → 404), `odd` igual a `1.00` ou `0.50` (`400`), corpo inválido (`400`), descrição duplicada no mesmo evento (`409`) e criação/edição/exclusão em evento `ENCERRADO` (`409`)
  - **Fase 3 — Apostadores (Sucesso)**: listagem paginada (`page` e `size`), filtro por `nome`, busca por `id`, criação (`POST` com `saldo` inicial `0.00`), criação/edição enviando `"saldo": 999999` (ignorado pelo backend, capturando `{{apostadorCriadoId}}`) e exclusão física do registro recém-criado (`/api/apostadores/{{apostadorCriadoId}}`)
  - **Fase 3 — Apostadores (Erros 400 / 404 / 409)**: `id` inválido (`abc` → 400), `id` negativo/inexistente (`-1`/`99999` → 404), paginação inválida (`400`), campos inválidos (`400`), data de nascimento futura (`400`), menor de 18 anos (`409`) e e-mail duplicado (`409`)
  - **Fase 4 — Autenticação e Segurança (UC01)**: consulta `/api/auth/me` como `ADMIN`, login inválido (`401`), logout (`POST /api/auth/logout` → `204`), `/api/auth/me` anônimo (`autenticado: false`), acesso não autenticado a `/api/eventos` (`401`), login como apostador `USER` (`maria.silva@email.com` / `aposta123`), bloqueio `403` ao tentar criar evento ou consultar `/api/apostadores/2`, consulta ao próprio cadastro `/api/apostadores/1` (`200`) e reautenticação final como `admin`
  - **Fase 5 — Carteira: Depósitos e Extrato (UC09, UC10, UC16)**: depósito válido como `ADMIN` (`R$ 500,00` → `201`), validações `0.00`/`-10.00` (`400`), limite máximo `10000.01` (`409`), apostador inexistente (`404`), extrato paginado e filtros por `tipo` (`DEPOSITO`) e período (`inicio`/`fim`, incluindo período invertido → `400`), troca de sessão para `USER` (`maria.silva@email.com` → depósito `R$ 250,00` com `saldoApos: 750.00` e próprio extrato `200`), bloqueio `403` em extrato/depósito de outro apostador (`/api/apostadores/2`), reautenticação `admin` e bloqueio de exclusão do apostador `1` com transações vinculadas (`409`)
  - **Fase 6 — Apostas Simples (UC06, UC15)**: login como `carlos.souza@email.com` (`201` em `POST /api/apostas` conferindo `oddRegistrada`, `retornoPotencial`, `status: PENDENTE` e `multipla: false`), falha `403` sem `X-XSRF-TOKEN`, validações `400` (`0.50`, `1000.01`, `1.001`, `opcaoId: null`), opção inexistente (`404`), conflitos `409` em evento `ENCERRADO` (ID `5`), `CANCELADO` (ID `6`) e já iniciado (ID `4`), troca para `lucas.pereira@email.com` (`saldo: 0.50` → `409` por saldo insuficiente) e tentativa como `ADMIN` (`403`)
  - **Fase 7 — Liquidação e Cancelamento (UC07, UC08)**: como `admin`, tentativa de encerramento do evento `7` com opção de outro evento (`409` executada antes do encerramento), opção inexistente no evento `8` (`404`), encerramento válido do evento `7` com opção `14` (`200`), dupla liquidação (`409`), encerramento de evento `CANCELADO` (`409`), `400`/`404` no encerramento, cancelamento válido do evento `8` (`200`), cancelamento de evento `ENCERRADO`/`CANCELADO` (`409`), `400`/`404` no cancelamento, bloqueio `403` como `USER` e reautenticação final como `admin`
  - **Fase 8 — Histórico, Limite Diário, Ranking e Múltipla (UC11–UC14)**:
    - **UC11 (`GET /api/apostas`)**: sessão `joao.santos@email.com` com listagem paginada (`200`), filtros `status=PENDENTE` e `status=GANHA` (`200`) e erros `400` (`status=INVALIDO`, `page=-1`).
    - **UC12 (`PUT /api/apostadores/{id}/limite-diario`)**: sessão `carlos.souza@email.com` definindo limite `50.00` (`200`), bloqueio `409` ao tentar apostar `60.00`, remoção com `{"valor": null}` (`200`), erros `400` (`valor: 0`, `-10`, `id: abc`), `403` ao tentar alterar outro apostador (`/2`) e `404` (`99999`) como `ADMIN`.
    - **UC14 (`GET /api/ranking`)**: consulta padrão do mês corrente (`200`, validando ordenação por lucro), período explícito `inicio`/`fim` (`200`) e erros `400` (`inicio > fim`, `page=-1`).
    - **UC13 (`POST /api/apostas` múltipla + recálculo/estorno)**: criação de 2 eventos futuros dedicados (`{{eventoMultiAId}}`, `{{eventoMultiBId}}`) e opções como `admin`, registro de 2 apostas múltiplas como `carlos.souza@email.com` (`201`, validando `multipla: true`, `oddRegistrada` e `selecoes`), erros `400` (`< 2` seleções), `409` (2 seleções do mesmo evento e evento encerrado) e `404` (opção inexistente), cancelamento do primeiro evento dedicado verificando `PENDENTE` com `oddRegistrada` recalculada, cancelamento do segundo evento verificando transição para `ANULADA` com `ESTORNO`, e reautenticação final como `admin`.

## Credenciais de teste (`DadosIniciais`)

| Usuário (`username`) | Senha | Papel (`role`) | `apostadorId` | Observação |
|---|---|---|---|---|
| `admin` | `admin123` | `ADMIN` | `null` | Administrador do sistema |
| `maria.silva@email.com` | `aposta123` | `USER` | `1` | Saldo inicial `0.00` |
| `joao.santos@email.com` | `aposta123` | `USER` | `2` | Possui apostas `GANHA`, `PERDIDA`, `PENDENTE` e `limiteDiario` `500.00` |
| `ana.oliveira@email.com` | `aposta123` | `USER` | `3` | Possui apostas `PERDIDA`, `ANULADA` e múltipla de 3 seleções |
| `carlos.souza@email.com` | `aposta123` | `USER` | `4` | Saldo inicial `590.00` e lucro `+90.00` |
| `lucas.pereira@email.com` | `aposta123` | `USER` | `5` | RNF08: saldo baixo (`0.50`) e exatamente 18 anos hoje |
| `rafael.costa@email.com` | `aposta123` | `USER` | `6` | RNF08: quase 18 anos (completa amanhã) |

## Como importar e executar (Sessão + CSRF)

1. Inicie o backend na porta padrão (`8080`) com o banco em memória recém-populado pela carga inicial (`DadosIniciais`).
2. No VS Code, abra a extensão **Thunder Client** → aba **Collections** → menu **Import** e selecione `docs/thunder-client/cassino-api.json`.
3. Crie ou selecione um ambiente ativo no Thunder Client (ex.: **Env** → **New Environment** chamado `Local`) para que `{{csrfToken}}` e as variáveis de IDs dinâmicos (`{{opcaoCriadaId}}`, `{{apostadorCriadoId}}`, `{{eventoMultiAId}}`, `{{opcaoMultiA1Id}}`, `{{opcaoMultiA2Id}}`, `{{eventoMultiBId}}`, `{{opcaoMultiB1Id}}`, `{{apostaMulti1Id}}`) sejam gravadas automaticamente pelos testes `Set Env Var`. O cookie de sessão (`JSESSIONID`) e o cookie `XSRF-TOKEN` são gerenciados automaticamente pelo Cookie Jar do Thunder Client.
4. Execute **Run All** na coleção:
   - A pasta **00 — Auth Setup** autentica como `admin` e atualiza `{{csrfToken}}` após o login (obrigatório porque o Spring Security rotaciona o token CSRF na autenticação).
   - Todas as chamadas `POST`, `PUT` e `DELETE` mutáveis enviam o header `X-XSRF-TOKEN: {{csrfToken}}` (exceto o teste explícito de bloqueio `403` sem CSRF na Fase 6).
   - As requisições da Fase 2 atuam apenas nos eventos `1`, `3` (`ABERTO`) e `5` (`ENCERRADO`) — preservando os registros após a exclusão do evento `2` na Fase 1 — e as exclusões das Fases 2 e 3 removem apenas os registros dedicados criados via variáveis dinâmicas.
   - As pastas **Fase 4** e **Fase 5** validam autenticação, autorização e carteira, sempre reautenticando como `admin` ao final.
   - As pastas **Fase 6**, **Fase 7** e **Fase 8** exercitam apostas simples, liquidação/cancelamento, histórico paginado, limite diário, ranking e apostas múltiplas (com recálculo de odd e estorno), encerrando com a sessão `admin` restaurada.
