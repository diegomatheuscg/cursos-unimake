# Guia de execução e testes

Este guia mostra como iniciar os serviços com Docker, testar o fluxo de produto, pedido e entrega, e visualizar os dados no MongoDB Compass.

## 1. Pré-requisitos

- Docker Desktop instalado e em execução;
- Visual Studio Code;
- Extensão **REST Client** (`humao.rest-client`) instalada no VS Code;
- MongoDB Compass, se quiser visualizar os dados;
- Um terminal aberto na pasta do repositório.

## 2. Subir os serviços

No PowerShell, entre na pasta `microservicos` e construa/inicie os containers:

```powershell
cd .\microservicos
docker compose up --build -d
```

Confira se os serviços estão ativos:

```powershell
docker compose ps
```

Devem aparecer `gateway`, `produtos`, `pedidos`, `entregas`, `postgres` e `mongo`. Para acompanhar os logs:

```powershell
docker compose logs -f
```

Para sair da visualização dos logs, pressione `Ctrl+C`; isso não encerra os containers.

## 3. Testar pela extensão REST Client

Com os serviços ativos:

1. Abra `gateway/requests.http` no VS Code.
2. Clique em **Send Request** acima da primeira requisição.
3. Envie as requisições na ordem do arquivo, clicando em **Send Request** em cada uma.

O arquivo testa o fluxo completo:

1. Criar um produto;
2. Criar um pedido usando o produto;
3. Criar uma entrega para o pedido;
4. Consultar o pedido e a entrega;
5. Atualizar o status da entrega para `EM_TRANSITO`.

O arquivo também verifica que um pedido inexistente e um status inválido são rejeitados com `400`. Esses dois casos têm uma asserção REST Client, então a validação fica verde quando o erro esperado é devolvido.

As respostas `200` e `201` indicam sucesso e aparecem na janela de resposta do VS Code. O arquivo usa os IDs retornados pelas requisições anteriores; por isso, envie-as na ordem. Cada execução cria novos registros e eles permanecem nos volumes do Docker.

Para repetir o fluxo, comece novamente pela requisição **Criar produto**.

## 4. Conferir os dados no MongoDB Compass

1. Mantenha os containers em execução.
2. No Compass, conecte usando:

   ```text
   mongodb://localhost:27018
   ```

3. Atualize a lista de bancos após executar as requisições no VS Code.
4. Confira:
   - `pedidos_db` → coleção `pedidos`;
   - `entregas_db` → coleção `entregas`.

O MongoDB só mostra um banco/coleção depois da primeira gravação. Os produtos ficam no PostgreSQL; o Compass não os exibe.

## 5. Endereços dos serviços

| Serviço | Endereço |
| --- | --- |
| Arquivo de testes REST Client | `gateway/requests.http` |
| API Gateway | `http://localhost:3000` |
| Produtos | `http://localhost:3001` |
| Pedidos | `http://localhost:3002` |
| Entregas | `http://localhost:3003` |
| PostgreSQL no host | `localhost:5433` |
| MongoDB no host | `localhost:27018` |

Use preferencialmente o Gateway na porta `3000`.

## 6. Encerrar ou reiniciar

Parar e remover os containers, mantendo os dados persistidos:

```powershell
docker compose down
```

Iniciar novamente:

```powershell
docker compose up -d
```

Para apagar também os dados de produtos, pedidos e entregas:

```powershell
docker compose down -v
```

**Atenção:** `down -v` apaga permanentemente os volumes e todos os registros salvos.

## 7. Problemas comuns

- **O VS Code não mostra “Send Request”:** confirme que a extensão REST Client está instalada e que o arquivo está salvo com a extensão `.http`.
- **Erro de conexão no Compass:** confirme que o container `mongo` está ativo e use `mongodb://localhost:27018`. Dentro do Docker, os serviços continuam usando `mongo:27017`.
- **Os bancos não aparecem:** execute o fluxo de teste e atualize a lista no Compass; bancos vazios ainda não aparecem.
- **A porta já está em uso:** encerre o processo que está usando a porta indicada ou ajuste a publicação de portas no `docker-compose.yml`.
