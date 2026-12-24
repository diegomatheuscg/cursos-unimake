# Backend — Fluxo

API REST do Fluxo, sistema de gestão financeira com carteiras pessoais e
compartilhadas. O backend é uma aplicação Spring Boot que autentica usuários
com JWT, aplica as permissões das carteiras e persiste os dados em MySQL.

Para a visão geral do produto, da arquitetura completa e do frontend, consulte
o [README do projeto](../README.md).

## Tecnologias

- Java 21
- Spring Boot 3.3
- Spring Web, Spring Security, Spring Data JPA e Hibernate
- MySQL
- JWT
- Maven
- SpringDoc / Swagger UI
- Apache PDFBox

## Organização do código

O código principal fica em `src/main/java/br/com/gestaofinanceira`:

- `controller`: endpoints REST.
- `service`: regras de negócio, acesso a serviços de e-mail e Gemini, geração
  de relatórios PDF e eventos de carteira.
- `repository`: consultas e persistência com Spring Data JPA.
- `entity`: entidades JPA e enums do domínio.
- `dto`: modelos de entrada e saída da API.
- `security`: validação de JWT, identidade autenticada, limitação de tentativas
  de autenticação e respostas de erro de segurança.
- `config`: configuração de segurança, CORS, OpenAPI e Gemini.
- `exception`: exceções de negócio e tratamento global de erros.

As controllers recebem as requisições e delegam as operações aos services. Os
services verificam as regras de negócio e usam os repositories para acessar o
banco. DTOs definem os dados aceitos e retornados pela API.

## Pré-requisitos

- JDK 21.
- Maven instalado (`mvn -version`).
- MySQL em execução.

Este repositório não inclui Maven Wrapper; use o Maven instalado na máquina.

## Configuração local

Os comandos abaixo partem da raiz do repositório e usam PowerShell. Copie o
arquivo de exemplo somente se ainda não existir um `.env` local:

```powershell
if (-not (Test-Path .\backend\.env)) {
    Copy-Item .\backend\.env.example .\backend\.env
}
```

Edite `backend\.env` e configure os valores necessários:

```env
DB_URL=jdbc:mysql://localhost:3306/findb?createDatabaseIfNotExist=true&useSSL=false&serverTimezone=UTC
DB_USERNAME=root
DB_PASSWORD=sua-senha-do-mysql
JWT_SECRET=seu-segredo-aleatorio-com-pelo-menos-32-caracteres
```

O banco padrão é `findb`. A URL tenta criá-lo automaticamente; se o usuário do
MySQL não tiver permissão, crie o banco antes de iniciar a API. Não compartilhe
nem versione o arquivo `.env`.

Variáveis opcionais:

| Variável | Uso |
| --- | --- |
| `PORT` | Porta HTTP; padrão local `8080`. |
| `JWT_EXPIRATION` | Validade do JWT em milissegundos; padrão `86400000`. |
| `FRONTEND_BASE_URL` | Origem do frontend permitida pelo CORS; padrão `http://localhost:5173`. |
| `MAIL_ENABLED` e `MAIL_*` | Configuração SMTP para e-mails; o envio fica desativado por padrão. |
| `PASSWORD_RESET_EXPOSE_DEBUG_TOKEN` | Expõe o token de redefinição para testes locais; mantenha `false` fora de desenvolvimento. |
| `GEMINI_API_KEY` e `GEMINI_MODEL` | Habilitam a geração opcional de análises financeiras. |

O Hibernate atualiza o schema automaticamente (`ddl-auto=update`). O projeto
não usa uma ferramenta de migração de banco.

## Executar

Na raiz do repositório:

```powershell
Set-Location backend
mvn spring-boot:run
```

A API fica disponível em `http://localhost:8080`. O endpoint de saúde é
`GET /actuator/health`.

## Endpoints principais

- `/auth`: cadastro, login, solicitação e redefinição de senha.
- `/api/v1/users/me`: perfil e alteração de senha.
- `/api/v1/categories`: categorias.
- `/api/v1/wallets`: carteiras e membros.
- `/api/v1/wallets/{walletId}/transactions`: lançamentos.
- `/api/v1/wallets/{walletId}/summary`: resumo financeiro.
- `/api/v1/wallets/{walletId}/reports/summary`: relatório PDF.
- `/api/v1/wallets/{walletId}/insights`: análise financeira opcional com Gemini.
- `/api/v1/wallets/{walletId}/events`: eventos de atualização da carteira via
  Server-Sent Events (SSE).

As rotas de autenticação, `GET /actuator/health` e a documentação OpenAPI são
públicas. As demais rotas exigem um JWT no cabeçalho
`Authorization: Bearer <token>`.

Com a API em execução, acesse o [Swagger UI](http://localhost:8080/swagger-ui/index.html)
ou a [especificação OpenAPI](http://localhost:8080/v3/api-docs).

## Testes e pacote

Na pasta `backend`, execute os testes:

```powershell
mvn test
```

Para compilar e gerar o JAR, ainda na pasta `backend`:

```powershell
mvn clean package
```

O artefato é criado em
`target/gestao-financeira-1.0-SNAPSHOT.jar`.
