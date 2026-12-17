# `docs/thunder-client/`

Coleção versionada do Thunder Client cobrindo todos os endpoints da API para testes manuais.

## Arquivo da coleção

- [`cassino-api.json`](./cassino-api.json): coleção exportável no formato Thunder Client (`v1.2`), organizada nas pastas:
  - **Fase 0 — Esqueleto**: `GET /api/eventos`
  - **Fase 1 — Eventos (Sucesso)**: listagem paginada, filtros por `status` e `modalidade`, busca por `id`, criação (`POST`), criação enviando `status` no corpo (ignorado, retornando `ABERTO`), edição (`PUT`) e exclusão (`DELETE`)
  - **Fase 1 — Eventos (Erros 400 / 404 / 409)**: `id` inválido (`abc` → 400), `id` negativo (`-1` → 404), `id` inexistente (`99999` → 404), paginação inválida (`400`), campos inválidos/vazios (`400`) e edição/exclusão de evento `ENCERRADO` (`409`)

## Como importar no Thunder Client

1. Inicie o backend na porta padrão (`8080`).
2. No VS Code, abra a extensão **Thunder Client** → aba **Collections** → menu **Import** e selecione `docs/thunder-client/cassino-api.json`.
