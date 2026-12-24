# Fluxo

O Fluxo é uma aplicação web para organizar as finanças pessoais ou de uma carteira compartilhada. Cada carteira reúne receitas e despesas, pode ter membros com permissões diferentes e oferece um resumo do período escolhido.

O projeto tem um frontend em React e uma API em Spring Boot. A interface conversa com a API usando JWT; os dados financeiros ficam em um banco MySQL.

## O que dá para fazer

- Criar uma conta, entrar, atualizar o perfil e alterar a senha.
- Recuperar a senha usando um token enviado por e-mail. Em desenvolvimento, o token pode ser exposto para teste pela configuração `PASSWORD_RESET_EXPOSE_DEBUG_TOKEN`.
- Criar carteiras, convidar membros pelo e-mail e definir seus papéis:
  - `OWNER`: controla a carteira e seus membros.
  - `EDITOR`: pode criar, alterar e excluir lançamentos.
  - `VIEWER`: pode consultar os dados.
- Organizar receitas e despesas por categoria.
- Filtrar lançamentos por período e consultar o resumo financeiro por carteira.
- Acompanhar o resumo mensal em um gráfico e ver os lançamentos recentes no dashboard.
- Exportar um relatório da carteira em PDF.
- Receber atualizações de lançamentos em tempo real enquanto a carteira está aberta.
- Solicitar uma análise financeira ao Google Gemini. A solicitação usa o nome da carteira, valores agregados e descrições dos lançamentos no período selecionado.

## Tecnologias

**Frontend:** React 19, Vite, React Router, Tailwind CSS, componentes Radix/shadcn, Recharts, React Hook Form e Zod.

**Backend:** Java 21, Spring Boot 3, Spring Security, JWT, Spring Data JPA/Hibernate, MySQL, Maven, SpringDoc/Swagger e Apache PDFBox.

## Organização

O repositório separa a aplicação em duas partes:

- `frontend/src/pages`: páginas de login, cadastro, dashboard, carteiras, categorias, lançamentos e perfil.
- `frontend/src/components`: componentes reutilizáveis de interface e autenticação.
- `frontend/src/contexts` e `frontend/src/lib`: estado da sessão e comunicação com a API.
- `backend/src/main/java/.../controller`: endpoints HTTP.
- `backend/src/main/java/.../service`: regras de negócio e autorização por carteira.
- `backend/src/main/java/.../repository`: acesso aos dados com Spring Data JPA.
- `backend/src/main/java/.../entity` e `dto`: entidades persistidas e formatos de entrada e saída da API.
- `backend/src/main/java/.../security`: autenticação JWT e configuração de segurança.

As controllers encaminham as requisições para os services; os repositories cuidam da persistência. A API usa DTOs nas requisições e respostas, em vez de expor diretamente as entidades do banco.

## Decisões de projeto

- A API é stateless: após o login, o frontend envia o JWT no cabeçalho `Authorization: Bearer ...`. As senhas são armazenadas com hash BCrypt.
- O acesso aos dados é validado no backend conforme a participação do usuário na carteira. Assim, a interface não é a única responsável por controlar permissões.
- MySQL foi escolhido como banco relacional. No ambiente local, o Hibernate atualiza o schema com `ddl-auto=update`; não há ferramenta de migração configurada neste projeto.
- O envio de e-mails é opcional e configurado por SMTP. O token de recuperação só deve ser exposto em ambiente local de teste.
- A integração com IA é opcional. Para gerar análises, o backend envia ao Gemini o nome da carteira, os totais financeiros e as descrições dos lançamentos do período solicitado.

## Pré-requisitos

- Java 21
- Maven
- MySQL em execução
- Node.js 20.19+ ou 22.12+, com npm

## Configuração e execução

Os comandos abaixo partem da pasta raiz do repositório e usam PowerShell.

### 1. Configure o backend

Copie o arquivo de exemplo:

```powershell
Copy-Item backend\.env.example backend\.env
```

Edite `backend\.env` e informe, no mínimo, os dados de acesso ao MySQL e um segredo JWT próprio com pelo menos 32 caracteres:

```env
DB_URL=jdbc:mysql://localhost:3306/findb?createDatabaseIfNotExist=true&useSSL=false&serverTimezone=UTC
DB_USERNAME=root
DB_PASSWORD=sua-senha-do-mysql
JWT_SECRET=use-um-segredo-aleatorio-com-pelo-menos-32-caracteres
JWT_EXPIRATION=86400000
```

O banco padrão se chama `findb`. A URL tenta criá-lo automaticamente; se o usuário do MySQL não tiver permissão para isso, crie o banco antes de iniciar a aplicação.

`DB_LEAK_DETECTION_THRESHOLD` define, em milissegundos, quando o HikariCP deve registrar uma conexão mantida por tempo excessivo; o exemplo usa `20000` (20 segundos). Esse aviso ajuda a localizar conexões retidas, mas não as fecha automaticamente.

Para habilitar o envio de e-mails, configure `MAIL_ENABLED=true` e os valores `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` e `MAIL_FROM`. Para testar a recuperação de senha sem SMTP, use `PASSWORD_RESET_EXPOSE_DEBUG_TOKEN=true` apenas localmente.

Para usar a análise financeira com IA, preencha `GEMINI_API_KEY` e, se necessário, `GEMINI_MODEL`. A aplicação funciona sem essa integração, mas a análise não ficará disponível.

Inicie a API:

```powershell
Set-Location backend
mvn spring-boot:run
```

### 2. Configure e inicie o frontend

Em outro terminal, na raiz do repositório:

```powershell
Copy-Item frontend\.env.example frontend\.env.local
Set-Location frontend
npm ci
npm run dev
```

O frontend abre normalmente em `http://localhost:5173` e usa `http://localhost:8080` como endereço da API. Se necessário, altere `VITE_API_BASE_URL` em `frontend\.env.local`.

## API e documentação

A API fica em `http://localhost:8080`. Os endpoints principais são:

- `/auth`: cadastro, login e recuperação de senha.
- `/api/v1/users/me`: perfil e alteração de senha.
- `/api/v1/categories`: categorias do usuário.
- `/api/v1/wallets`: carteiras, membros e lançamentos.
- `/api/v1/wallets/{walletId}/summary`: resumo financeiro.
- `/api/v1/wallets/{walletId}/reports/summary`: relatório PDF.
- `/api/v1/wallets/{walletId}/insights`: análise com IA.
- `/api/v1/wallets/{walletId}/events`: eventos de atualização da carteira.

Com o backend em execução, a documentação interativa está em [http://localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html). A especificação OpenAPI em JSON fica em `http://localhost:8080/v3/api-docs`. As rotas da API, exceto as de autenticação e saúde, exigem JWT.

## Verificações

Na pasta `backend`:

```powershell
mvn test
```

Na pasta `frontend`:

```powershell
npm run lint
npm run build
```
