# 🎰 Sistema de Cassino Online (créditos fictícios)

> **AV4 – Desenvolvimento de Sistemas em Arquitetura MVC**
> Universidade do Estado da Bahia (UNEB) · Departamento de Ciências Exatas e da Terra, Campus I
> Colegiado de Sistemas de Informação · Semestre 2026.2
> Disciplina: Linguagem de Programação III · Professor: Vagner Fonseca

⚠️ **Aviso:** o sistema trabalha **exclusivamente com créditos fictícios**. Não há integração com meios de pagamento reais.

---

## 1. Tema e objetivo

Sistema web de apostas em eventos (esportivos ou similares) com carteira de créditos fictícios, desenvolvido em arquitetura **MVC**, com separação clara entre Model, Controller e View.

## 2. Integrantes

| Nome | Responsabilidade principal |
|---|---|
| Lucas Vinicius | _a definir_ |
| _Integrante 2_ | _a definir_ |
| _Integrante 3_ | _a definir_ |
| _Integrante 4_ | _a definir_ |
| _Integrante 5_ | _a definir_ |

## 3. Tecnologias e versões

> Preencher com as versões realmente usadas no projeto.

| Camada | Tecnologia | Versão |
|---|---|---|
| Backend | Java | _a definir_ |
| Backend | Spring Boot (Web, Data JPA, Validation) | _a definir_ |
| Banco de dados | H2 (em memória) ou outro relacional | _a definir_ |
| Frontend | Angular | _a definir_ |
| Frontend | Angular Material | _a definir_ |
| Ferramentas | Maven/Gradle, Node.js, npm, Git | _a definir_ |
| Testes de API | Thunder Client | _a definir_ |

## 4. Funcionalidades

**Obrigatórias**

- **RF01** – CRUD de apostadores (nome, e-mail, data de nascimento, saldo)
- **RF02** – CRUD de eventos (participantes, modalidade, início, status Aberto/Encerrado/Cancelado)
- **RF03** – Opções de aposta por evento, com odd
- **RF04** – Registrar aposta com retorno potencial (valor × odd) antes de confirmar
- **RF05** – Encerrar evento informando a opção vencedora e liquidar as apostas automaticamente
- **RF06** – Depositar créditos fictícios e exibir o extrato da carteira
- **RF07** – Histórico de apostas (Pendente, Ganha, Perdida, Anulada)

**Desejáveis** (marcar as implementadas)

- [ ] **RF08** – Limite diário de valor apostado (jogo responsável)
- [ ] **RF09** – Aposta múltipla (odd = produto das odds)
- [ ] **RF10** – Ranking de apostadores por lucro no período

## 5. Regras de negócio

| ID | Regra |
|---|---|
| RN01 | Apostador deve ter 18 anos ou mais na data do cadastro |
| RN02 | Aposta só é aceita se saldo ≥ valor; o valor é debitado e gera transação no extrato |
| RN03 | Não aceita aposta em evento que não esteja Aberto ou cujo início já passou |
| RN04 | Liquidação: Ganha credita valor × odd registrada; Perdida não credita; evento Cancelado anula e estorna; aposta não é liquidada duas vezes |
| RN05 | Valor da aposta entre mínimo e máximo (**definir: ex. 1 a 1.000**) e odd sempre > 1,00 |

## 6. Modelo de dados

**Entidades:** `Apostador`, `Evento`, `OpcaoAposta`, `Aposta`, `Transacao`

**Relacionamentos:**

- Evento 1:N OpcaoAposta
- Apostador 1:N Aposta
- OpcaoAposta 1:N Aposta
- Apostador 1:N Transacao

> Inserir aqui o diagrama ER/classes (imagem em `docs/`).

## 7. Arquitetura

```
backend/
└── src/main/java/.../cassino
    ├── controller/   # recebe a requisição, aciona @Valid e delega ao service
    ├── service/      # toda a regra de negócio (RN01–RN05)
    ├── repository/   # Spring Data JPA (somente acesso a dados)
    ├── model/        # entidades JPA e enums
    ├── dto/          # objetos de entrada e saída da API
    └── exception/    # exceções de domínio + @RestControllerAdvice

frontend/
└── src/app
    ├── apostadores/  # components, models, services, rotas
    ├── eventos/
    ├── apostas/
    ├── carteira/
    └── shared/       # diálogos reutilizáveis e pipes
```

## 8. Como executar

### Backend

```bash
cd backend
# comando de execução (ex.: ./mvnw spring-boot:run)
```

- URL base: `http://localhost:8080/api` _(ajustar se necessário)_
- Console do banco (se H2): `http://localhost:8080/h2-console` _(ajustar se necessário)_

### Frontend

```bash
cd frontend
npm install
ng serve
```

- URL: `http://localhost:4200`
- Comunicação com o backend sem erro de CORS (proxy do Angular ou configuração no Spring).

## 9. Dados de teste

A carga inicial roda automaticamente ao iniciar a aplicação (mínimo de 5 registros por entidade principal) e inclui casos que violam regras para a demonstração.

| Cenário | Dado | Regra demonstrada |
|---|---|---|
| Apostador com saldo baixo | _a definir_ | RN02 |
| Apostador menor de 18 anos | _a definir_ | RN01 |
| Evento já encerrado | _a definir_ | RN03 |
| Evento já iniciado | _a definir_ | RN03 |
| Evento cancelado | _a definir_ | RN04 |

## 10. Endpoints

> Preencher com exemplos de JSON reais. Estrutura sugerida (substantivos no plural, sem verbos na URL):

| Método | Endpoint | Descrição | Status de sucesso |
|---|---|---|---|
| GET | `/api/apostadores` | Lista paginada | 200 |
| GET | `/api/apostadores/{id}` | Busca por id | 200 |
| POST | `/api/apostadores` | Cria apostador | 201 |
| PUT | `/api/apostadores/{id}` | Atualiza apostador | 200 |
| DELETE | `/api/apostadores/{id}` | Exclui apostador | 204 |
| GET/POST/PUT/DELETE | `/api/eventos` | CRUD de eventos | 200/201/200/204 |
| POST | `/api/apostas` | Registra aposta | 201 |
| GET | `/api/apostas` | Histórico de apostas | 200 |
| POST | `/api/transacoes` | Depósito de créditos | 201 |
| GET | `/api/transacoes` | Extrato da carteira | 200 |

**Exemplo de JSON (a completar para cada endpoint):**

```json
{
  "apostadorId": 1,
  "opcaoApostaId": 3,
  "valor": 50.00
}
```

**Erros:** 400 (dados inválidos), 404 (inexistente), 409 (regra de negócio violada), com mensagens em português e sem stack trace.

## 11. Coleção de requisições

Coleção do Thunder Client versionada em `docs/thunder-client/`, cobrindo todos os endpoints.

## 12. Referências

- Documento AV4 – Desenvolvimento de Sistemas em Arquitetura MVC (`AV4.pdf`)
- Barema da Avaliação IV – Projeto MVC (`AV4_BAREMA_PROJETO_MVC.pdf`)
- Especificação de RF/RN/RNF por tema (`AV4_ProjetosMVC_RF_RN.pdf`)
- [Spring Initializr](https://start.spring.io) · [Spring Boot](https://spring.io/projects/spring-boot) · [Angular](https://angular.dev) · [Angular Material](https://material.angular.io)
