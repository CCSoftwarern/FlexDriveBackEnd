# Relatório de execução e cobertura dos testes

**Projeto:** FlexDrive / LojaCarro  
**Data da execução:** 01/12/2026  
**Stack:** Spring Boot 3.5.7, JUnit 5, Mockito, MockMvc, H2  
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
| `IntegracaoTest` | Integração | 10 | 0 | 0 | 0 |
| `UsuarioCrudIntegracaoTest` | Integração | 5 | 0 | 0 | 0 |
| **Total** | | **43** | **0** | **0** | **0** |

**Taxa de sucesso:** 100%  
**Tempo total do build:** ~20 s

## 3. Cobertura geral

| Métrica | Coberto | Total | Percentual |
|---|---:|---:|---:|
| Instruções | 2.004 | 2.803 | **71,5%** |
| Linhas | 455 | 621 | **73,3%** |
| Métodos | 130 | 176 | **73,9%** |
| Complexidade | 163 | 305 | **53,4%** |
| Branches | 146 | 258 | **56,6%** |

## 4. Cobertura por pacote

| Pacote | Linhas cobertas | Cobertura de linhas | Cobertura de instruções |
|---|---:|---:|---:|
| `security` | 79/81 | **97,5%** | 99,3% |
| `config` | 19/19 | **100,0%** | 100,0% |
| `dto` | 2/2 | **100,0%** | 100,0% |
| `model` | 41/55 | **74,5%** | 72,3% |
| `controllers` | 102/147 | **69,4%** | 70,2% |
| `services` | 200/294 | **68,0%** | 63,1% |
| `exception` | 9/17 | **52,9%** | 52,3% |
| raiz (`LojaCarroApplication`) | 3/6 | **50,0%** | 33,3% |

## 5. Cobertura por classe (principais)

| Classe | Linhas cobertas | Cobertura |
|---|---:|---:|
| `SecurityConfig` | 50/50 | 100,0% |
| `AuthController` | 60/60 | 100,0% |
| `JwtAuthFilter` | 13/13 | 100,0% |
| `OpenApiConfig` | 12/12 | 100,0% |
| `WebConfig` | 7/7 | 100,0% |
| `LogService` | 3/3 | 100,0% |
| `JwtService` | 16/18 | 88,9% |
| `AgendamentoController` | 27/31 | 87,1% |
| `AgendamentoService` | 107/132 | 81,1% |
| `Carro` | 41/55 | 74,5% |
| `UsuarioService` | 29/40 | 72,5% |
| `UsuarioController` | 4/7 | 57,1% |
| `GlobalExceptionHandler` | 9/17 | 52,9% |
| `CarroService` | 48/91 | 52,7% |
| `LoginAttemptService` | 11/26 | 42,3% |
| `LojaCarroApplication` | 1/4 | 25,0% |
| `CarroController` | 6/43 | 14,0% |

## 6. Análise dos resultados

### Pontos fortes

- **Autenticação e segurança:** `AuthController`, `SecurityConfig` e `JwtAuthFilter` com 100% de linhas cobertas.
- **Regras de agendamento:** `AgendamentoService` com 81,1%, incluindo conflito de horário, disponibilidade, cancelamento e permissões.
- **Integração real:** os testes de integração sobem o contexto Spring, passam pelo filtro JWT, controller, service e repositório, com persistência no H2.

### Pontos com menor cobertura

- **`CarroController` (14%):** os endpoints de upload de imagem e os endpoints legados (`/getCarro`, `/deleteCarro`, `/updateCarro`, `/teste`) não têm testes.
- **`LoginAttemptService` (42,3%):** o controle de tentativas de login tem poucos cenários exercitados.
- **`CarroService` (52,7%):** métodos legados (`deleteByModelo`, `updateByModelo`, `saveFromLegacy`) não são cobertos.
- **`GlobalExceptionHandler` (52,9%):** nem todos os tratamentos de exceção foram disparados pelos testes.

### Observação sobre as entidades com Lombok

`Usuario`, `Agendamento` e `Log` usam `@Data`, então getters, setters e construtores são gerados pelo Lombok e marcados com `@lombok.Generated`. O JaCoCo ignora código gerado, por isso essas classes não aparecem no relatório. Isso não significa ausência de teste: elas são exercitadas indiretamente pelos testes de service e de integração.

## 7. Conclusão

- **43 testes executados, 100% de sucesso.**
- **73,3% de cobertura de linhas** e **71,5% de instruções**.
- As camadas de segurança, autenticação e agendamento — que concentram as regras de negócio mais importantes — estão bem cobertas.
- As lacunas estão em endpoints legados, upload de arquivos e tratamento de exceções, que podem ser cobertos em uma próxima etapa.
