# Relatório de execução e cobertura dos testes

**Projeto:** FlexDrive / LojaCarro  
**Data da execução:** 05/12/2026  
**Stack:** Spring Boot 3.5.7, JUnit 5, Mockito, MockMvc, H2, RabbitMQ  
**Ferramenta de cobertura:** JaCoCo 0.8.14

## 1. Como reproduzir

```powershell
.\mvnw.cmd test
```

O comando executa os testes e gera o relatório em:

- HTML: `target/site/jacoco/index.html`
- CSV: `target/site/jacoco/jacoco.csv`
- XML: `target/site/jacoco/jacoco.xml`
- Relatórios do Surefire: `target/surefire-reports/`

Para abrir o HTML no Windows:

```powershell
start target\site\jacoco\index.html
```

## 2. Resultado da execução

| Classe de teste | Tipo | Testes | Falhas | Erros | Ignorados |
|---|---|---:|---:|---:|---:|
| `AuthControllerTest` | Unitário | 11 | 0 | 0 | 0 |
| `AgendamentoServiceTest` | Unitário | 11 | 0 | 0 | 0 |
| `CarroServiceTest` | Unitário | 6 | 0 | 0 | 0 |
| `LogServiceTest` | Unitário | 5 | 0 | 0 | 0 |
| `LogPersistenciaServiceTest` | Unitário | 3 | 0 | 0 | 0 |
| `IntegracaoTest` | Integração | 10 | 0 | 0 | 0 |
| `UsuarioCrudIntegracaoTest` | Integração | 5 | 0 | 0 | 0 |
| `LogIntegracaoTest` | Integração | 7 | 0 | 0 | 0 |
| **Total** | | **58** | **0** | **0** | **0** |

**Taxa de sucesso:** 100%  
**Tempo total do build:** ~30 s

## 3. Cobertura geral

| Métrica | Coberto | Total | Percentual |
|---|---:|---:|---:|
| Instruções | 2.581 | 3.568 | **72,3%** |
| Linhas | 557 | 760 | **73,3%** |
| Métodos | 155 | 213 | **72,8%** |
| Complexidade | 193 | 362 | **53,3%** |
| Branches | 167 | 298 | **56,0%** |

## 4. Cobertura por pacote

| Pacote | Linhas cobertas | Cobertura de linhas | Cobertura de instruções |
|---|---:|---:|---:|
| `security` | 93/95 | **97,9%** | 99,4% |
| `dto` | 13/17 | **76,5%** | 72,1% |
| `model` | 41/55 | **74,5%** | 72,3% |
| `controllers` | 109/155 | **70,3%** | 71,1% |
| `services` | 270/376 | **71,8%** | 69,3% |
| `exception` | 9/17 | **52,9%** | 52,3% |
| raiz (`LojaCarroApplication`) | 3/6 | **50,0%** | 33,3% |
| `config` | 19/39 | **48,7%** | 46,8% |

## 5. Cobertura por classe (principais)

| Classe | Linhas cobertas | Cobertura |
|---|---:|---:|
| `SecurityConfig` | 64/64 | 100,0% |
| `AuthController` | 63/63 | 100,0% |
| `LogController` | 4/4 | 100,0% |
| `LogPersistenciaService` | 28/28 | 100,0% |
| `LogResponse` | 10/14 | 71,4% |
| `JwtAuthFilter` | 13/13 | 100,0% |
| `OpenApiConfig` | 12/12 | 100,0% |
| `WebConfig` | 7/7 | 100,0% |
| `JwtService` | 16/18 | 88,9% |
| `AgendamentoController` | 27/31 | 87,1% |
| `AgendamentoService` | 119/144 | 82,6% |
| `LogService` | 23/28 | 82,1% |
| `UsuarioService` | 36/47 | 76,6% |
| `Carro` | 41/55 | 74,5% |
| `UsuarioController` | 4/7 | 57,1% |
| `GlobalExceptionHandler` | 9/17 | 52,9% |
| `CarroService` | 50/98 | 51,0% |
| `LoginAttemptService` | 11/26 | 42,3% |
| `LojaCarroApplication` | 1/4 | 25,0% |
| `CarroController` | 6/44 | 13,6% |
| `RabbitLogConfig` | 0/5 | 0,0% |
| `UsuarioPadraoConfig` | 0/15 | 0,0% |

## 6. Análise dos resultados

### Pontos fortes

- **Autenticação e segurança:** `AuthController`, `SecurityConfig` e `JwtAuthFilter` com 100% de linhas cobertas.
- **Regras de agendamento:** `AgendamentoService` com 82,6%, incluindo conflito de horário, disponibilidade, cancelamento e permissões.
- **Logs:** `LogService` com 82,1%; o `LogServiceTest` cobre o contrato da mensagem (`horario`, `id_carro`, `id_usuario`, `operacao`, `parametros`), o `id_usuario` vindo do JWT e a tolerância a falha do broker. O produtor **só publica** na fila: não grava mais no banco, a persistência fica a cargo do leitor via `POST /log`.
- **Endpoint de gravação:** `LogController` e `LogPersistenciaService` com 100%; o `LogIntegracaoTest` valida gravação com HTTP Basic, 401 sem credenciais/senha errada e 400 com operação vazia.
- **Consulta de logs:** `GET /log` testado com token de ADMIN (lista ordenada), 401 sem token e 403 com token de CLIENTE.
- **Integração real:** os testes de integração sobem o contexto Spring, passam pelo filtro JWT, controller, service e repositório, com persistência no H2.

### Pontos com menor cobertura

- **`CarroController` (13,6%):** os endpoints de upload de imagem e os endpoints legados (`/getCarro`, `/deleteCarro`, `/updateCarro`, `/teste`) não têm testes.
- **`LoginAttemptService` (42,3%):** o controle de tentativas de login tem poucos cenários exercitados.
- **`CarroService` (51,0%):** métodos legados (`deleteByModelo`, `updateByModelo`, `saveFromLegacy`) não são cobertos.
- **`RabbitLogConfig` (0%) e `UsuarioPadraoConfig` (0%):** são classes de configuração/infraestrutura; a primeira depende de um broker real e a segunda só roda no start da aplicação com `app.seed.enabled=true`.
- **`GlobalExceptionHandler` (52,9%):** nem todos os tratamentos de exceção foram disparados pelos testes.

### Observação sobre as entidades com Lombok

`Usuario`, `Agendamento` e `Log` usam `@Data`, então getters, setters e construtores são gerados pelo Lombok e marcados com `@lombok.Generated`. O JaCoCo ignora código gerado, por isso essas classes não aparecem no relatório. Isso não significa ausência de teste: elas são exercitadas indiretamente pelos testes de service e de integração.

## 7. Conclusão

- **58 testes executados, 100% de sucesso.**
- **73,3% de cobertura de linhas** e **72,3% de instruções**.
- As camadas de segurança, autenticação, agendamento e logs — que concentram as regras de negócio mais importantes — estão bem cobertas.
- As lacunas estão em endpoints legados, upload de arquivos, configuração de infraestrutura e tratamento de exceções, que podem ser cobertos em uma próxima etapa.
