# ✅ Lista de Tarefas – Sistema de Cassino Online (AV4 LP3)

## Legenda de status

Substitua o espaço dentro dos colchetes conforme o andamento:

| Status | Como escrever |
|---|---|
| Não iniciada | `[ ]` |
| Em andamento | `[⏳]` |
| Concluída | `[✅]` |

**Exemplo:** `- [⏳] Implementar RN02 em ApostaService`

> Referências: RF/RN/RNF conforme `AV4_ProjetosMVC_RF_RN.pdf`; critérios A1 a F3 conforme `AV4_BAREMA_PROJETO_MVC.pdf`.

---

## 🗂️ 0. Planejamento geral

- [ ] Registrar o tema "Sistema de Cassino Online" e os integrantes na planilha do TEAMS
- [ ] Definir a divisão de tarefas entre os integrantes
- [ ] Criar o repositório Git e combinar o fluxo de commits (RNF30)
- [ ] Definir valores ajustáveis e documentá-los (mínimo/máximo de aposta, ex.: 1 a 1.000)
- [ ] Desenhar o diagrama de classes/ER das 5 entidades
- [ ] Definir se serão implementados os desejáveis RF08, RF09 e RF10

---

## ⚙️ 1. BACKEND (Spring Boot)

### 1.1 Estrutura e configuração (D1, D2)
- [ ] Gerar o projeto no Spring Initializr (Web, JPA, Validation, H2/driver do banco)
- [ ] Criar os pacotes `controller`, `service`, `repository`, `model`, `dto`, `exception` (RNF01)
- [ ] Configurar `application.properties` (banco, `server.error.include-stacktrace=never`) (RNF19)
- [ ] Configurar CORS ou proxy (RNF16)
- [ ] Padronizar nomenclatura: PascalCase/camelCase e sufixos de papel (RNF05)

### 1.2 Model e DTOs
- [ ] Criar entidade `Apostador`
- [ ] Criar entidade `Evento`
- [ ] Criar entidade `OpcaoAposta`
- [ ] Criar entidade `Aposta`
- [ ] Criar entidade `Transacao`
- [ ] Criar enums: `StatusEvento`, `StatusAposta`, `TipoTransacao` (RNF09)
- [ ] Criar DTOs de entrada e saída (sem expor entidades JPA) (RNF04)

### 1.3 Repositories
- [ ] Criar repositories das 5 entidades (somente acesso a dados) (RNF03)
- [ ] Criar consultas no banco para buscas e filtros, sem `findAll()` + filtro em memória (RNF14)
- [ ] Habilitar paginação na listagem principal (RNF14)

### 1.4 Services e regras de negócio (E1)
- [ ] **RF01** – CRUD de apostadores
- [ ] **RF02** – CRUD de eventos
- [ ] **RF03** – Manter opções de aposta com odd
- [ ] **RF04** – Registrar aposta com cálculo do retorno potencial
- [ ] **RF05** – Encerrar evento e liquidar apostas automaticamente
- [ ] **RF06** – Depósito de créditos e extrato da carteira
- [ ] **RF07** – Histórico de apostas por apostador
- [ ] **RN01** – Validar idade mínima de 18 anos no cadastro
- [ ] **RN02** – Validar saldo, debitar valor e gerar transação
- [ ] **RN03** – Bloquear aposta em evento não Aberto ou já iniciado
- [ ] **RN04** – Liquidação (Ganha, Perdida, Anulada/estorno) sem liquidar duas vezes
- [ ] **RN05** – Validar faixa do valor da aposta e odd > 1,00
- [ ] Garantir que a liquidação e o registro de aposta sejam transacionais (`@Transactional`)
- [ ] Comentar as regras de negócio não óbvias nos services (D3)

### 1.5 Controllers e API REST (C1, D2)
- [ ] Criar endpoints RESTful em substantivos no plural, sem verbos na URL (RNF12)
- [ ] Usar GET, POST, PUT e DELETE conforme a semântica
- [ ] Retornar status corretos: 200, 201, 204, 400, 404, 409 (RNF13)
- [ ] Garantir que controllers não acessem repository nem tenham regra de negócio (RNF02)
- [ ] Validar o id nos endpoints (RNF17)

### 1.6 Validação e tratamento de erros (E3)
- [ ] Aplicar Bean Validation nos DTOs (`@NotBlank`, `@Positive`, `@Email`, etc.) com `@Valid` (RNF17)
- [ ] Criar exceções de domínio (`RecursoNaoEncontradoException`, `RegraNegocioException`)
- [ ] Criar `@RestControllerAdvice` global (RNF18)
- [ ] Mensagens de erro em português, indicando campo ou regra (RNF19)
- [ ] Testar via API: id inexistente (404), id inválido (400), campo vazio (400) e RN violada (409)

### 1.7 Segurança (F3)
- [ ] Verificar que não há SQL montado por concatenação (RNF26)
- [ ] Impedir que o cliente defina id, saldo e status via JSON (RNF27)

### 1.8 Desejáveis
- [ ] **RF08** – Limite diário de valor apostado
- [ ] **RF09** – Aposta múltipla
- [ ] **RF10** – Ranking de apostadores por lucro

---

## 🗄️ 2. BANCO DE DADOS (JPA/Hibernate)

- [ ] Escolher o banco (H2 em memória ou relacional) (RNF06)
- [ ] Mapear relacionamentos com `@OneToMany` e `@ManyToOne`, sem ids soltos (RNF07)
- [ ] Definir restrições de coluna (`nullable`, `length`, `unique`) coerentes com as RN (RNF09)
- [ ] Usar `BigDecimal` para valores monetários e `LocalDate`/`LocalDateTime` para datas (RNF10)
- [ ] Criar a carga inicial com 5 ou mais registros por entidade (RNF08)
- [ ] Incluir na carga inicial casos de violação: saldo baixo, menor de idade, evento encerrado, evento cancelado
- [ ] Testar exclusão de registro com dependentes (bloqueio com mensagem, cascata ou exclusão lógica) (F2)
- [ ] Conferir no console do banco o resultado do CRUD

---

## 🖥️ 3. FRONTEND (Angular)

### 3.1 Estrutura e rotas (A1, A2)
- [ ] Criar o projeto Angular e instalar o Angular Material (RNF23)
- [ ] Organizar por funcionalidade: components, models, services e rotas (RNF01)
- [ ] Criar a pasta `shared` com diálogos reutilizáveis e pipes
- [ ] Declarar rotas para todas as telas, incluindo rotas com parâmetro (`edit/:id`) que carregam o registro ao recarregar (RNF21)
- [ ] Criar a página inicial com menu de navegação persistente
- [ ] Garantir fluxo completo só pela interface, com ações de cancelar/voltar e retorno à listagem

### 3.2 Telas
- [ ] Apostadores: listagem, cadastro e edição
- [ ] Eventos: listagem, cadastro e edição
- [ ] Opções de aposta (odds) por evento
- [ ] Registrar aposta com exibição do retorno potencial antes de confirmar
- [ ] Encerrar evento com seleção da opção vencedora
- [ ] Carteira: depósito e extrato
- [ ] Histórico de apostas com status
- [ ] Estado vazio com mensagem em todas as listagens

### 3.3 Integração com o backend (C1, C2, C3)
- [ ] Centralizar chamadas HTTP em services com `HttpClient`, nunca nos componentes (RNF15)
- [ ] Definir a URL da API em constante única por service
- [ ] Criar interfaces (models) para tipar os dados
- [ ] Atualizar listas e saldo sem recarregar a página
- [ ] Exibir mensagens específicas do backend em português ao violar RN
- [ ] Tratar backend desligado com mensagem amigável, sem travar a tela

### 3.4 Interface e usabilidade (B1 a B4)
- [ ] Aplicar o Angular Material de forma consistente em todas as telas
- [ ] Remover qualquer texto provisório ("works!", "teste")
- [ ] Testar responsividade em 360, 768 e 1280 px, sem rolagem horizontal (RNF22)
- [ ] Usar Reactive Forms com Validators e `mat-error`, bloqueando envio inválido (RNF20)
- [ ] Adicionar indicador de carregamento e mensagens de sucesso/erro (snackbar) (RNF24)
- [ ] Adicionar confirmação antes de excluir
- [ ] Usar pipes para moeda, data e status
- [ ] Adicionar `aria-label` em botões só com ícone, rótulos nos campos e navegação por teclado (RNF25)

---

## 📦 4. DOCUMENTAÇÃO E ENTREGA (D3)

- [ ] Completar o README (integrantes, versões, passo a passo, dados de teste, endpoints com JSON) (RNF28)
- [ ] Montar a coleção do Thunder Client cobrindo todos os endpoints (RNF29)
- [ ] Conferir que todos os integrantes têm commits no Git (RNF30)
- [ ] Executar o projeto do zero seguindo o README
- [ ] Ensaiar a apresentação: fluxo principal, testes de RN pela API e os 3 casos de erro
- [ ] Combinar a divisão interna dos pontos e informar ao professor por escrito
