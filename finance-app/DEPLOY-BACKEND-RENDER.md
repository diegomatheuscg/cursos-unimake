# Deploy do backend com Docker, Docker Hub e Render

Este guia usa a estrutura atual deste repositório, Java 21 e o `Dockerfile` que
fica na pasta `backend`. O JAR gerado pelo projeto é
`gestao-financeira-1.0-SNAPSHOT.jar`.

> O exemplo da documentação que usa Java 17 e `backend-0.0.1-SNAPSHOT.jar` não
> corresponde a este projeto. Não altere esses valores no Dockerfile atual.

## 1. Pré-requisitos

- JDK 21 instalado.
- Maven instalado e disponível no terminal (`mvn -version`).
- Docker Desktop instalado e em execução.
- Conta no [Docker Hub](https://hub.docker.com/) e no [Render](https://render.com/).
- Um banco MySQL acessível pela internet, com host, porta, nome do banco,
  usuário e senha.

Este repositório não contém `mvnw`/`mvnw.cmd`; por isso, os comandos abaixo usam
o Maven instalado na máquina.

## 2. Gerar o JAR

Abra um terminal na raiz do repositório e entre na pasta do backend:

```powershell
Set-Location backend
java -version
mvn -version
mvn clean package
```

Confirme que o JAR foi criado:

```powershell
Get-ChildItem .\target\gestao-financeira-1.0-SNAPSHOT.jar
```

Se o comando terminar sem erros, o JAR está pronto para ser incluído na imagem.

## 3. Construir a imagem Docker

Ainda na pasta `backend`, construa a imagem para a plataforma exigida pelo
Render (`linux/amd64`):

```powershell
docker build --platform linux/amd64 -t backend-app:latest .
```

O Dockerfile já usa Java 21 (`eclipse-temurin:21-jre-alpine`) e copia o JAR
gerado no passo anterior. Confira se a imagem foi criada:

```powershell
docker image ls backend-app
```

## 4. Criar um repositório no Docker Hub e enviar a imagem

1. No Docker Hub, crie um repositório chamado `finance-app-backend`. Escolha
   **Public** para que o Render possa baixar a imagem sem credenciais, ou
   **Private** para restringir o acesso.
2. Se o Docker Desktop já estiver conectado à conta Docker Hub correta, talvez
   o terminal já esteja autenticado também. Para confirmar, execute:

   ```powershell
   docker login
   ```

   Se aparecer `Login Succeeded`, pode continuar. Se o Docker pedir login,
   autentique-se com seu usuário Docker Hub.
3. Crie uma tag com seu usuário Docker Hub. Troque `SEU_USUARIO` pelo seu nome
   de usuário real, em letras minúsculas:

   ```powershell
   docker tag backend-app:latest SEU_USUARIO/finance-app-backend:latest
   ```

4. Envie a imagem:

   ```powershell
   docker push SEU_USUARIO/finance-app-backend:latest
   ```

   Por exemplo, se seu usuário for `mariana123`, use
   `mariana123/finance-app-backend:latest` nos dois comandos.

## 5. Criar o serviço no Render

1. No Render Dashboard, selecione **+ New** e crie um **Web Service**.
2. Em **Source Code**, selecione **Existing Image**.
3. Informe a imagem:

   ```text
   docker.io/SEU_USUARIO/finance-app-backend:latest
   ```

   Substitua `SEU_USUARIO` pelo mesmo usuário usado nos comandos do Docker Hub.

4. Se a imagem for privada, crie/selecione uma credencial do Docker Hub no
   Render. Prefira um access token do Docker Hub com permissão de leitura; não
   coloque a senha ou o token dentro da imagem ou do repositório.
5. Selecione nome, região e plano do serviço e configure o health check como:

   ```text
   /actuator/health
   ```

6. Em **Environment**, cadastre as variáveis de ambiente do backend (não
   configure `PORT`; o Render fornece essa variável):

   | Variável | Valor |
   | --- | --- |
   | `DB_URL` | URL JDBC do seu MySQL externo |
   | `DB_USERNAME` | Usuário do banco |
   | `DB_PASSWORD` | Senha do banco |
   | `JWT_SECRET` | Segredo aleatório com pelo menos 32 caracteres |
   | `JWT_EXPIRATION` | Opcional; padrão `86400000` |
   | `FRONTEND_BASE_URL` | URL pública do frontend, por exemplo `https://meu-frontend.onrender.com` |
   | `MAIL_ENABLED` | `false` se não for configurar e-mail |
   | `PASSWORD_RESET_EXPOSE_DEBUG_TOKEN` | `false` |
   | `GEMINI_API_KEY` | Opcional; configure apenas se usar a integração com Gemini |

   Use os valores de conexão fornecidos pelo seu provedor MySQL. Não use
   `localhost` em `DB_URL`: dentro do container, `localhost` é o próprio
   container, não o banco remoto. Configure SSL conforme as instruções do
   provedor do banco.

   `FRONTEND_BASE_URL` deve ser a origem do frontend (protocolo e domínio, sem
   caminhos como `/login`). Essa é a origem permitida pelo CORS e também é usada
   nos links de redefinição de senha. O Render injeta `PORT` automaticamente;
   a aplicação usa essa variável para escolher a porta.

7. Clique em **Deploy** e acompanhe os logs até o serviço ficar disponível.
   O Render mostrará a URL pública da API.

## 6. Apontar o frontend para a API

No serviço onde o frontend está hospedado, defina a variável de build:

```env
VITE_API_BASE_URL=https://URL_PUBLICA_DA_API_NO_RENDER
```

Use aqui a URL do **backend** fornecida pelo Render. Já em
`FRONTEND_BASE_URL` no serviço do backend, use a URL do **frontend**. Depois de
alterar a variável do frontend, gere um novo build/deploy dele.

## 7. Publicar uma nova versão

Depois de alterar o backend, repita os passos de build e envio usando a mesma
tag `latest`. Serviços do Render que usam uma imagem pré-construída não fazem
deploy automaticamente quando uma imagem nova é enviada ao Docker Hub. No
Render, abra o serviço e selecione **Manual Deploy > Deploy latest reference**.

## Referências

- [Deploy de uma imagem Docker existente no Render](https://render.com/docs/deploying-an-image)
- [Docker Hub](https://hub.docker.com/)
