# `docs/thunder-client/`

Coleção versionada do Thunder Client cobrindo todos os endpoints da API para testes manuais.

## Arquivo da coleção

- [`cassino-api.json`](./cassino-api.json): coleção exportável no formato Thunder Client (`v1.2`), organizada nas pastas:
  - **Fase 0 — Esqueleto**: `GET /api/eventos`
  - **Fase 1 — Eventos (Sucesso)**: listagem paginada, filtros por `status` e `modalidade`, busca por `id`, criação (`POST`), criação enviando `status` no corpo (ignorado, retornando `ABERTO`), edição (`PUT`) e exclusão (`DELETE` do evento `2`)
  - **Fase 1 — Eventos (Erros 400 / 404 / 409)**: `id` inválido (`abc` → 400), `id` negativo (`-1` → 404), `id` inexistente (`99999` → 404), paginação inválida (`400`), campos inválidos/vazios (`400`) e edição/exclusão de evento `ENCERRADO` (`409`)
  - **Fase 2 — Opções de Aposta (Sucesso)**: listagem de opções nos eventos `1` e `3` (`ABERTO`), criação (`POST`) no evento `1` e criação dedicada no evento `3` (`id 13`), edição (`PUT /api/opcoes/13`) e exclusão (`DELETE /api/opcoes/13`)
  - **Fase 2 — Opções de Aposta (Erros 400 / 404 / 409)**: `eventoId`/`id` inválido (`abc` → 400) ou inexistente (`99999` → 404), `odd` igual a `1.00` ou `0.50` (`400`), corpo inválido (`400`), descrição duplicada no mesmo evento (`409`) e criação/edição/exclusão em evento `ENCERRADO` (`409`)
  - **Fase 3 — Apostadores (Sucesso)**: listagem paginada (`page` e `size`), filtro por `nome`, busca por `id`, criação (`POST` com `saldo` inicial `0.00`), criação/edição enviando `"saldo": 999999` (ignorado pelo backend) e exclusão física do registro recém-criado (`id 7`)
  - **Fase 3 — Apostadores (Erros 400 / 404 / 409)**: `id` inválido (`abc` → 400), `id` negativo/inexistente (`-1`/`99999` → 404), paginação inválida (`400`), campos inválidos (`400`), data de nascimento futura (`400`), menor de 18 anos (`409`) e e-mail duplicado (`409`)

## Como importar e executar

1. Inicie o backend na porta padrão (`8080`) com o banco em memória recém-populado pela carga inicial (`DadosIniciais`).
2. No VS Code, abra a extensão **Thunder Client** → aba **Collections** → menu **Import** e selecione `docs/thunder-client/cassino-api.json`.
3. A coleção foi planejada para execução sequencial (**Run All**) das Fases 0 a 3 sem interferência entre pastas: as requisições da Fase 2 atuam apenas nos eventos `1`, `3` (`ABERTO`) e `5` (`ENCERRADO`) — preservando os registros após a exclusão do evento `2` na Fase 1 — e as exclusões das Fases 2 e 3 removem apenas registros dedicados criados na própria pasta.
