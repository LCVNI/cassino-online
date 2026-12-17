# Roteiro de Implementação – Sistema de Cassino Online

> AV4 · Linguagem de Programação III · UNEB · 2026.2 · Spring Boot + Angular
> Complementa: `Casos_de_Uso_Estendidos_Cassino_Online.pdf` (o quê), `er_cassino_online.png` (dados), `estilos.md` (como escrever) e `TAREFAS.md` (checklist técnico detalhado).
> Este arquivo é o **guia geral** do projeto (ordem, decisões, integração, demonstração e riscos). As tarefas detalhadas de cada fase ficam divididas em dois arquivos para reduzir conflitos de Git:
>
> - **Backend e Banco (JPA/Hibernate):** [`roteiro_backend.md`](./roteiro_backend.md)
> - **Frontend (Angular):** [`roteiro_frontend.md`](./roteiro_frontend.md)

**Legenda de status** (use a mesma no `TAREFAS.md`): `[ ]` não iniciada · `[⏳]` em andamento · `[✅]` concluída

**Trilhas:** **[D]** banco (entidades JPA e carga inicial) · **[B]** backend · **[F]** frontend · **[T]** testes na API

> **Por que `[D]` fica com o Backend?** Em Spring Boot + JPA/Hibernate, a modelagem de banco (`@Entity`, enums, relacionamentos, `@Version` e `CommandLineRunner`) vive dentro de `backend/` e está diretamente acoplada a `Repository` e `Service`. O rótulo `[D]` continua destacado em `roteiro_backend.md` caso uma pessoa específica fique responsável pela modelagem.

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

1. **Fatia vertical por fase**: cada fase só é considerada concluída quando o caso de uso funciona de ponta a ponta (banco, API, tela e teste), nunca deixando todas as telas para o final. Assim sempre existe algo demonstrável.
2. **Paralelismo por contrato**: no início de cada fase, Backend e Frontend alinham URL, JSON de `RequestDTO`/`ResponseDTO` e códigos HTTP (`400`, `404`, `409`). Com o contrato fechado, o Frontend já cria rotas, `model`, `service` (com mock temporário, se necessário) e telas enquanto a API é implementada.
3. **Esqueleto andante primeiro**: uma versão mínima que atravessa todas as camadas (tela, API, banco) antes de qualquer funcionalidade (Cockburn, *walking skeleton*).
4. **Regra de negócio só vale no backend** (barema E1). A tela pode validar para ajudar o usuário, mas a API precisa rejeitar sozinha.
5. **Um caso de uso por vez, commits pequenos** (Conventional Commits, ver `estilos.md` §5).
6. **Teste na API antes da integração com a tela**: se o Thunder Client não passa, a tela não vai passar.

### O ciclo de cada caso de uso (repita em todas as fases)

| Passo | O que fazer | Frente | Trilha |
|---|---|---|---|
| 1 | Reler o caso de uso (fluxo principal, alternativos, exceções) e as RN; fechar o **contrato da API** (rotas, DTOs e erros) | Conjunto | – |
| 2 | Criar/ajustar entidade, enum e `Repository` conforme o ER | Backend | D |
| 3 | Criar DTOs (`RequestDTO`/`ResponseDTO`) e `Mapper` | Backend | B |
| 4 | Implementar o `Service` com as regras (`@Transactional` quando mexer em saldo) | Backend | B |
| 5 | Criar o `Controller` (só recebe, valida e delega) e as exceções de domínio | Backend | B |
| 6 | Testar no Thunder Client: **sucesso + cada exceção do caso de uso** (404, 400, 409) | Backend | T |
| 7 | Criar `model`, `service` Angular (URL em constante) e rotas *(pode iniciar após o passo 1)* | Frontend | F |
| 8 | Criar tela, formulário (Reactive Forms), diálogos, pipes e estado vazio | Frontend | F |
| 9 | Integrar com a API real, conferir feedback (carregamento, sucesso/erro, confirmação) e 360/768/1280 px | Frontend | F |
| 10 | Atualizar dados iniciais, README e a coleção do Thunder Client; commit; marcar as tarefas | Conjunto | – |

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

## 5. Fases e tabela de integração

Acompanhe a execução detalhada em:
- [`roteiro_backend.md`](./roteiro_backend.md) — **Backend e Banco** (`[D]`, `[B]`, `[T]`)
- [`roteiro_frontend.md`](./roteiro_frontend.md) — **Frontend** (`[F]`)

### Tabela de integração (Back + Front)

| Fase | Escopo | Cobre | Contrato / alinhamento conjunto | Critério de "pronto" da fase |
|---|---|---|---|---|
| **0** | Preparação e esqueleto andante | Ambiente e proxy | Estruturar repo (`backend/`, `frontend/`, `docs/`), revisar `er_cassino_online.png` e fechar D1–D3 | Linha criada no banco aparece na tela, aba Network mostra 200 e H2 console confirma o dado |
| **1** | UC04 Manter Eventos | RF02 · RNF01–03, 11–12, 14, 17–21 · A1, C1, D1, E3, F2 | Fechar formato de `EventoRequestDTO`/`ResponseDTO`, `PageDTO` e `ErroResposta` *(define o padrão das demais)* | CRUD completo funciona pela interface e API; F5 em `/eventos/edit/3` recarrega o registro |
| **2** | UC05 Manter Opções de Aposta | RF03 · RN05 · RNF07, 10 · E1, F1 | Fechar payload de `OpcaoAposta` e rotas `GET/POST /api/eventos/{eventoId}/opcoes` e `PUT/DELETE /api/opcoes/{id}` | É possível montar um evento com 3 opções (vitória A, empate, vitória B) pela tela |
| **3** | UC03 Apostadores e UC02 Cadastro | RF01 · RN01 · RNF11, 17, 20, 27 · F2, E1 | Fechar `ApostadorDTO` (sem `saldo` no request) e comportamento de exclusão (bloqueio 409 ou lógica) | **Marco F2/RNF11:** Evento e Apostador com CRUD completo; fazer demonstração interna |
| **4** | UC01 Autenticar *(se D2 = sim)* | Complementar (301) · RNF16, 19, 27 | Alinhar login (`/api/auth/login`, `/csrf`, `/me`), cookie de sessão, CSRF e proxy | Login/logout e rotas protegidas funcionando; coleções das Fases 1 a 3 reexecutadas |
| **5** | Carteira (UC16, UC09, UC10) | RF06 · RN02 · RNF10, 14, 24 | Fechar payload de depósito, formato de `Transacao` (`saldoApos`) e filtros de extrato | Depositar aumenta o saldo, atualiza o cabeçalho e aparece no extrato com `saldoApos` correto |
| **6** | Apostar (UC15, UC06) | RF04 · RN02–05 · E1, E3 | Fechar `ApostaRequestDTO`/`ResponseDTO` (sem apostador no JSON se houver login) e mensagens de RN | Apostar reduz o saldo, cria transação `APOSTA` e a aposta aparece como `PENDENTE` |
| **7** | Encerrar e cancelar (UC07, UC08) | RF05 · RN04 · E1 (maior peso), E3 | Fechar endpoints `.../encerramento` e `.../cancelamento`, payload da opção vencedora e DTO de resumo | Com 3 apostas (2 na vencedora, 1 em outra), saldos, transações `PREMIO` e status corretos; repetir dá 409 |
| **8** | Histórico e desejáveis (UC11–14) | RF07 *(+ RF08–10)* | Fechar filtros de `GET /api/apostas?status=&page=`; decidir desejáveis (D4) e seus contratos | Histórico filtrado funcionando (+ desejáveis aprovados pelo grupo) |
| **9** | Polimento e ensaio | B1–B3, C3, D3, RNF08 | Revisar documentação, checklist final e fluxo completo de apresentação | Projeto roda do zero seguindo o README; apresentação ensaiada com cronômetro e plano B |

### Tarefas estritamente conjuntas

**Fase 0:**
- [ ] Estruturar repositório: pastas `backend/`, `frontend/`, `docs/`; `.gitignore` (`target/`, `node_modules/`); `.editorconfig`; `estilos.md`; diagrama ER (`er_cassino_online.png`) e casos de uso (`Casos_de_Uso_Estendidos_Cassino_Online.pdf`) em `docs/`.
- [ ] Revisar o ER em grupo (`er_cassino_online.png`) e fechar as decisões D1 a D3.

**Fase 9:**
- [ ] **Documentação:** README completo, coleção do Thunder Client cobrindo todos os endpoints, `docs/` com casos de uso, ER e estes roteiros (D3).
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
| Frontend travado ou contrato divergente | Fechar URLs, DTOs e códigos HTTP no início da fase; usar mock temporário no service até a API subir |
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
