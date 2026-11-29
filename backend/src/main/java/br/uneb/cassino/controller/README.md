# `controller/`

Controllers REST da API (`/api/...`). Recebem as requisições HTTP, acionam `@Valid` nos DTOs e delegam ao `service` correspondente (sem regra de negócio nem acesso direto a `repository`).
