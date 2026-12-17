# `docs/thunder-client/`

Coleção versionada do Thunder Client cobrindo todos os endpoints da API para testes manuais.

## Arquivo da coleção

- [`cassino-api.json`](./cassino-api.json): coleção exportável no formato Thunder Client (`v1.2`), organizada nas pastas:
  - **00 — Auth Setup (Pré-Fases)**: `GET /api/auth/csrf` (captura `{{csrfToken}}`) → `POST /api/auth/login` (`admin` / `admin123` via `application/x-www-form-urlencoded`) → `GET /api/auth/csrf` (atualiza `{{csrfToken}}` após a rotação do login)
  - **Fase 0 — Esqueleto**: `GET /api/eventos`
  - **Fase 1 — Eventos (Sucesso)**: listagem paginada, filtros por `status` e `modalidade`, busca por `id`, criação (`POST`), criação enviando `status` no corpo (ignorado, retornando `ABERTO`), edição (`PUT`) e exclusão (`DELETE` do evento `2`)
  - **Fase 1 — Eventos (Erros 400 / 404 / 409)**: `id` inválido (`abc` → 400), `id` negativo (`-1` → 404), `id` inexistente (`99999` → 404), paginação inválida (`400`), campos inválidos/vazios (`400`) e edição/exclusão de evento `ENCERRADO` (`409`)
  - **Fase 2 — Opções de Aposta (Sucesso)**: listagem de opções nos eventos `1` e `3` (`ABERTO`), criação (`POST`) no evento `1` e criação dedicada no evento `3` (`id 13`), edição (`PUT /api/opcoes/13`) e exclusão (`DELETE /api/opcoes/13`)
  - **Fase 2 — Opções de Aposta (Erros 400 / 404 / 409)**: `eventoId`/`id` inválido (`abc` → 400) ou inexistente (`99999` → 404), `odd` igual a `1.00` ou `0.50` (`400`), corpo inválido (`400`), descrição duplicada no mesmo evento (`409`) e criação/edição/exclusão em evento `ENCERRADO` (`409`)
  - **Fase 3 — Apostadores (Sucesso)**: listagem paginada (`page` e `size`), filtro por `nome`, busca por `id`, criação (`POST` com `saldo` inicial `0.00`), criação/edição enviando `"saldo": 999999` (ignorado pelo backend) e exclusão física do registro recém-criado (`id 7`)
  - **Fase 3 — Apostadores (Erros 400 / 404 / 409)**: `id` inválido (`abc` → 400), `id` negativo/inexistente (`-1`/`99999` → 404), paginação inválida (`400`), campos inválidos (`400`), data de nascimento futura (`400`), menor de 18 anos (`409`) e e-mail duplicado (`409`)
  - **Fase 4 — Autenticação e Segurança (UC01)**: consulta `/api/auth/me` como `ADMIN`, login inválido (`401`), logout (`POST /api/auth/logout` → `204`), `/api/auth/me` anônimo (`autenticado: false`), acesso não autenticado a `/api/eventos` (`401`), login como apostador `USER` (`maria.silva@email.com` / `aposta123`), bloqueio `403` ao tentar criar evento ou consultar `/api/apostadores/2`, consulta ao próprio cadastro `/api/apostadores/1` (`200`) e reautenticação final como `admin`
  - **Fase 5 — Carteira: Depósitos e Extrato (UC09, UC10, UC16)**: depósito válido como `ADMIN` (`R$ 500,00` → `201`), validações `0.00`/`-10.00` (`400`), limite máximo `10000.01` (`409`), apostador inexistente (`404`), extrato paginado e filtros por `tipo` (`DEPOSITO`) e período (`inicio`/`fim`, incluindo período invertido → `400`), troca de sessão para `USER` (`maria.silva@email.com` → depósito `R$ 250,00` com `saldoApos: 750.00` e próprio extrato `200`), bloqueio `403` em extrato/depósito de outro apostador (`/api/apostadores/2`), reautenticação `admin` e bloqueio de exclusão do apostador `1` com transações vinculadas (`409`)

## Credenciais de teste (`DadosIniciais`)

| Usuário (`username`) | Senha | Papel (`role`) | `apostadorId` |
|---|---|---|---|
| `admin` | `admin123` | `ADMIN` | `null` |
| `maria.silva@email.com` | `aposta123` | `USER` | `1` |
| `joao.santos@email.com` | `aposta123` | `USER` | `2` |
| `ana.oliveira@email.com` | `aposta123` | `USER` | `3` |
| `carlos.souza@email.com` | `aposta123` | `USER` | `4` |
| `lucas.pereira@email.com` | `aposta123` | `USER` | `5` |

## Como importar e executar (Sessão + CSRF)

1. Inicie o backend na porta padrão (`8080`) com o banco em memória recém-populado pela carga inicial (`DadosIniciais`).
2. No VS Code, abra a extensão **Thunder Client** → aba **Collections** → menu **Import** e selecione `docs/thunder-client/cassino-api.json`.
3. Crie ou selecione um ambiente ativo no Thunder Client (ex.: **Env** → **New Environment** chamado `Local`) para que a variável `{{csrfToken}}` seja gravada automaticamente pelos testes `Set Env Var` (`json.token` → `{{csrfToken}}`) das requisições `GET /api/auth/csrf`. O cookie de sessão (`JSESSIONID`) e o cookie `XSRF-TOKEN` são gerenciados automaticamente pelo Cookie Jar do Thunder Client.
4. Execute **Run All** na coleção:
   - A pasta **00 — Auth Setup** autentica como `admin` e atualiza `{{csrfToken}}` após o login (obrigatório porque o Spring Security rotaciona o token CSRF na autenticação).
   - Todas as chamadas `POST`, `PUT` e `DELETE` das Fases 1 a 5 enviam o header `X-XSRF-TOKEN: {{csrfToken}}`.
   - As requisições da Fase 2 atuam apenas nos eventos `1`, `3` (`ABERTO`) e `5` (`ENCERRADO`) — preservando os registros após a exclusão do evento `2` na Fase 1 — e as exclusões das Fases 2 e 3 removem apenas registros dedicados criados na própria pasta.
   - A pasta **Fase 4** valida `401`, logout (`204`), `USER` (`403` e `200`) e reautentica como `admin` ao final.
   - A pasta **Fase 5** valida depósitos (`201`, `400`, `404`, `409`), extrato paginado/filtrado (`200`, `400`, `404`), troca para sessão `USER` (depósito/extrato próprio `201`/`200` e acesso cruzado `403`) e bloqueio `409` ao tentar excluir apostador com transações vinculadas.
