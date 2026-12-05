# FlexDrive BackEnd

BackEnd do projeto final da Loja de carros (Spring Boot + MySQL + JWT).

## Como rodar

```powershell
.\mvnw.cmd test
.\mvnw.cmd package
java -jar target\LojaCarro-0.0.1-SNAPSHOT.war
```

- API/Swagger: <http://localhost:8080/swagger-ui/index.html>
- Usuario padrao: `admin@flexdrive.com` / `admin123`
- Cliente padrao: `cliente@flexdrive.com` / `cliente123`

O banco (`claudemyr`) e as tabelas sao criados automaticamente ao subir.

## Logs via RabbitMQ

Toda operacao de escrita e login/registro gera uma mensagem com os campos
`horario`, `id_carro`, `id_usuario`, `operacao` e `parametros`.
Este backend publica na fila `logs.novocar` e tambem expoe `POST /log`
(HTTP Basic `aluno` / `12345`, sem JWT) para o consumidor futuro gravar na
tabela `log`. O front consulta com `GET /log` usando o JWT de ADMIN.
O broker local usa `aluno` / `12345` por padrao (alternativa: `admin` / `admin`).

Detalhes de instalacao local, configuracao remota e como ver as mensagens:
[RABBITMQ.md](RABBITMQ.md).

## Testes

```powershell
.\mvnw.cmd test
start target\site\jacoco\index.html
```

Resultados e cobertura: [RELATORIO_TESTES.md](RELATORIO_TESTES.md).
