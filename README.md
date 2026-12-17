# Lab Aberto · Empréstimos de laboratório

[![Testes](https://github.com/gustavoLeonn/emprestimos-laboratorio/actions/workflows/tests.yml/badge.svg)](https://github.com/gustavoLeonn/emprestimos-laboratorio/actions/workflows/tests.yml)

Aplicação em Java para cadastrar equipamentos, emprestá-los a um responsável e registrar a devolução. O inventário mostra a disponibilidade de cada item e o histórico registra retiradas e devoluções.

**Java 21 · Spring Boot · Spring Data JPA · H2 · JUnit 6 · Cypress**

## Demonstração

Com o JDK 21 e o Maven 3.9 ou superior, execute na raiz do projeto:

```sh
mvn spring-boot:run -Dspring-boot.run.profiles=demo
```

Abra [http://127.0.0.1:8080](http://127.0.0.1:8080). O modo `demo` carrega equipamentos e equipes fictícias em memória. No PowerShell, coloque `'-Dspring-boot.run.profiles=demo'` entre aspas.

1. Cadastre um **Projetor portátil** com o código `PRJ-01`.
2. Selecione **Emprestar** e informe `Equipe Aurora` como responsável. O item aparece como **Emprestado**.
3. Selecione **Devolver** e confirme. O item volta a **Disponível**, e as duas movimentações aparecem no histórico.

Para usar o inventário persistente, execute `mvn spring-boot:run`. O banco fica em `data/` e mantém os registros após reiniciar a aplicação.

## Regra de empréstimo

```mermaid
stateDiagram-v2
    state "Disponível" as Disponivel
    [*] --> Disponivel: cadastrar
    Disponivel --> Emprestado: emprestar
    Emprestado --> Disponivel: devolver
```

**Cada equipamento pode ter um único empréstimo ativo.** A API bloqueia a linha do equipamento no banco dentro da transação antes de conferir a disponibilidade. Se dois pedidos chegam juntos, um registra o empréstimo e o outro recebe `409 Conflict`. A devolução usa o ID do empréstimo original, para que uma solicitação repetida nunca devolva um empréstimo mais recente.

## API

| Método e rota | Operação |
| --- | --- |
| `GET /api/equipamentos` | Inventário com situação atual. |
| `GET /api/equipamentos/{id}` | Detalhe de um equipamento. |
| `POST /api/equipamentos` | Cadastrar com `code` e `name`. |
| `GET /api/emprestimos` | Histórico de empréstimos. |
| `GET /api/emprestimos/{id}` | Detalhe de um empréstimo. |
| `POST /api/emprestimos` | Emprestar com `equipmentId` e `borrower`. |
| `POST /api/emprestimos/{id}/devolucao` | Registrar a devolução do empréstimo. |

Códigos patrimoniais são únicos. A API retorna `400` para dados inválidos, `404` para registros inexistentes e `409` para conflitos, com um detalhe exibido pela interface.

## Testes

- **JUnit** — `mvn verify` testa a API por HTTP com H2 em memória. Inclui concorrência entre empréstimos, validação, código duplicado e devolução repetida.
- **Cypress** — com Node.js 22 ou 24 e a aplicação aberta na porta 8080, execute `npm ci` e `npm run test:e2e`. Os cenários percorrem o fluxo completo pela interface e simulam um empréstimo concorrente que a interface ainda não recebeu.
- **GitHub Actions** — o [workflow](.github/workflows/tests.yml) executa as duas suítes com um banco isolado a cada push e pull request.
