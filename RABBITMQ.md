# Logs via RabbitMQ

Este backend **nao grava os logs no banco**. Cada operacao de escrita gera um DTO
(`LogMensagemDTO`) que e publicado em uma fila do RabbitMQ. Um segundo backend
(futuro consumidor) le essa fila e persiste no banco.

## Fluxo

```
Requisicao HTTP
  -> JwtAuthFilter (principal = Usuario)
  -> Controller / Service
  -> LogService.registrar(operacao, idCarro, parametros)
       -> monta LogMensagemDTO
       -> RabbitTemplate.convertAndSend
            exchange: logs.exchange
            routing key: logs
            fila: logs.novocar
  -> consumidor futuro -> POST /log -> tabela log
```

Se o RabbitMQ estiver fora do ar, o `LogService` apenas registra um aviso e a
operacao do cliente continua normalmente.

## Contrato da mensagem

```json
{
  "horario": "2026-12-03T15:10:22.431",
  "id_carro": 7,
  "id_usuario": 2,
  "operacao": "CRIAR_AGENDAMENTO",
  "parametros": "{\"idAgendamento\":15,\"dataHora\":\"2026-12-04T10:00:00\",\"idCliente\":2}"
}
```

| Campo | Origem |
|---|---|
| `horario` | `LocalDateTime.now()` no momento do registro |
| `id_carro` | id do carro envolvido (ou `null`) |
| `id_usuario` | usuario autenticado no JWT (ou informado no login/registro) |
| `operacao` | nome da operacao (tabela abaixo) |
| `parametros` | JSON em texto com os dados da operacao (nunca inclui senha) |

## Operacoes logadas

| Operacao | Onde |
|---|---|
| `REGISTRAR_USUARIO` | `POST /auth/register` |
| `LOGIN` | `POST /auth/login` |
| `CRIAR_CARRO` | `POST /carro/salvar` e endpoints legados de criacao |
| `ATUALIZAR_CARRO` | `PUT /carro/{id}` |
| `DELETAR_CARRO` | `DELETE /carro/{id}` |
| `ATUALIZAR_CARRO_POR_MODELO` | `POST /carro/updateCarro` |
| `DELETAR_CARRO_POR_MODELO` | `POST /carro/deleteCarro` |
| `UPLOAD_IMAGEM` | `POST /carro/upload` |
| `CRIAR_AGENDAMENTO` | `POST /agendamento` |
| `ALTERAR_STATUS_AGENDAMENTO` | `PATCH /agendamento/{id}/status` |
| `CANCELAR_AGENDAMENTO` | `PATCH /agendamento/{id}/cancelar` |
| `ATUALIZAR_USUARIO` | `PUT /usuario/update/{id}` |
| `EXCLUIR_USUARIO` | `DELETE /usuario/delete/{id}` |

Consultas (`GET`) nao geram log.

## Endpoint de gravacao (consumidor)

O consumidor futuro le a fila e envia cada mensagem para:

```http
POST http://localhost:8080/log
Authorization: Basic YWx1bm86MTIzNDU=
Content-Type: application/json
```

Corpo (a mesma mensagem publicada no RabbitMQ):

```json
{
  "horario": "2026-12-03T10:00:00",
  "id_carro": 7,
  "id_usuario": 2,
  "operacao": "CRIAR_CARRO",
  "parametros": "{\"modelo\":\"Onix\"}"
}
```

Resposta `201 Created` com o registro salvo (inclui o `id`).

Exemplo com `curl`:

```bash
curl -u aluno:12345 -X POST http://localhost:8080/log \
  -H "Content-Type: application/json" \
  -d '{"horario":"2026-12-03T10:00:00","id_carro":7,"id_usuario":2,"operacao":"CRIAR_CARRO","parametros":"{\"modelo\":\"Onix\"}"}'
```

Credenciais: `app.log.usuario` / `app.log.senha` (padrao `aluno` / `12345`;
alternativa `admin` / `admin`). **Nao usa JWT.** O endpoint grava na tabela `log`.

### Consulta no front (JWT)

O painel administrativo consulta os logs com o token JWT normal do projeto:

```http
GET http://localhost:8080/log
Authorization: Bearer <token de ADMIN>
```

Resposta `200 OK`, com os logs mais recentes primeiro:

```json
[
  {
    "id": 2,
    "horario": "2026-12-03T11:00:00",
    "id_carro": 2,
    "id_usuario": 1,
    "operacao": "CRIAR_CARRO",
    "parametros": "{\"modelo\":\"Onix\"}"
  }
]
```

Sem token: `401`. Com token de `CLIENTE`: `403`.

## Credenciais do broker

Por padrao a aplicacao conecta com **`aluno` / `12345`**.

Se o RabbitMQ estiver configurado com **`admin` / `admin`**, use:

```powershell
java -jar target\LojaCarro-0.0.1-SNAPSHOT.war --spring.rabbitmq.username=admin --spring.rabbitmq.password=admin
```

Ou defina `RABBIT_USER=admin` e `RABBIT_PASSWORD=admin`. A interface web usa as
mesmas credenciais do broker.

## Opcao 1: RabbitMQ local

### Com Docker

```powershell
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3-management
```

Aguarde alguns segundos e abra a interface: <http://localhost:15672>  
Usuario/senha: `guest` / `guest`.

A imagem oficial so cria o usuario `guest`. Como a aplicacao usa `aluno` por
padrao, crie o usuario no container:

```powershell
docker exec rabbitmq rabbitmqctl add_user aluno 12345
docker exec rabbitmq rabbitmqctl set_permissions -p / aluno ".*" ".*" ".*"
docker exec rabbitmq rabbitmqctl set_user_tags aluno administrator
```

A tag `administrator` (ou pelo menos `management`) e o que libera o acesso ao
painel. Sem ela o RabbitMQ responde **"Not management user"**.

Alternativa: rode a aplicacao com `RABBIT_USER=guest` e `RABBIT_PASSWORD=guest`.

### Instalacao nativa no Windows

1. Instale o **Erlang/OTP 64-bit** compativel com a versao do RabbitMQ.
2. Instale o **RabbitMQ Server**.
3. Confira o servico:

   ```powershell
   Get-Service RabbitMQ
   ```

4. Habilite a interface de gerenciamento (no "RabbitMQ Command Prompt"):

   ```cmd
   rabbitmq-plugins enable rabbitmq_management
   ```

5. Crie o usuario usado pela aplicacao (ou use `admin` / `admin`):

   ```cmd
   rabbitmqctl add_user aluno 12345
   rabbitmqctl set_permissions -p / aluno ".*" ".*" ".*"
   rabbitmqctl set_user_tags aluno administrator
   ```

6. Abra <http://localhost:15672> e entre com `aluno` / `12345`.

Portas: **5672** (AMQP) e **15672** (interface web).

## Opcao 2: RabbitMQ remoto

A aplicacao usa as variaveis abaixo. Sem elas, o padrao e o broker local.

| Variavel | Padrao | Exemplo remoto |
|---|---|---|
| `RABBIT_HOST` | `localhost` | `seu-host.rmq.cloudamqp.com` |
| `RABBIT_PORT` | `5672` | `5671` (TLS) |
| `RABBIT_USER` | `aluno` | usuario do provedor |
| `RABBIT_PASSWORD` | `12345` | senha do provedor |
| `RABBIT_VHOST` | `/` | vhost informado pelo provedor |
| `RABBIT_SSL` | `false` | `true` |
| `LOG_RABBIT_ENABLED` | `true` | `false` para desligar |

### Exemplo com CloudAMQP

O painel do CloudAMQP entrega uma URL parecida com:

```
amqps://usuario:senha@seu-host.rmq.cloudamqp.com/vhost
```

No PowerShell:

```powershell
$env:RABBIT_HOST="seu-host.rmq.cloudamqp.com"
$env:RABBIT_PORT="5671"
$env:RABBIT_USER="usuario"
$env:RABBIT_PASSWORD="senha"
$env:RABBIT_VHOST="vhost"
$env:RABBIT_SSL="true"

java -jar target\LojaCarro-0.0.1-SNAPSHOT.war
```

### Perfil pronto para remoto

Tambem existe o perfil `rabbit-remoto`, que so muda a porta para `5671` e liga TLS:

```powershell
java -jar target\LojaCarro-0.0.1-SNAPSHOT.war --spring.profiles.active=dev,rabbit-remoto
```

Para um broker remoto **sem** TLS, use `RABBIT_SSL=false` e `RABBIT_PORT=5672`.

## Como ver as mensagens

1. Abra <http://localhost:15672>.
2. Aba **Queues and Streams** -> fila `logs.novocar`.
3. Use **Get messages** para inspecionar o JSON.

As mensagens ficam acumuladas na fila enquanto o consumidor nao existir.

## Desligar o RabbitMQ

```powershell
java -jar target\LojaCarro-0.0.1-SNAPSHOT.war --app.log.rabbit.enabled=false
```

Nesse modo o log e apenas impresso no console e o sistema continua funcionando.

## Problemas comuns

| Sintoma | Causa provavel |
|---|---|
| `Connection refused` ao iniciar | RabbitMQ nao esta rodando ou a porta 5672 esta bloqueada |
| `ACCESS_REFUSED` | usuario/senha/vhost incorretos; confira `aluno`/`12345` ou `admin`/`admin` |
| `Not management user` | usuario sem tag `management`/`administrator`; rode `rabbitmqctl set_user_tags <usuario> administrator` e entre novamente |
| `401` no `POST /log` | credenciais Basic erradas; confira `app.log.usuario` / `app.log.senha` |
| Nada aparece em `logs.novocar` | `app.log.rabbit.enabled=false` ou a operacao foi um `GET` |
| Fila nao existe | o broker foi iniciado depois da aplicacao; reinicie a aplicacao |
| Timeout em cada escrita | broker inacessivel; o `connection-timeout` esta em 2s |
