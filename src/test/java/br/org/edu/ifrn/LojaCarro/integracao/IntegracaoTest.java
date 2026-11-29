package br.org.edu.ifrn.LojaCarro.integracao;

import br.org.edu.ifrn.LojaCarro.model.Carro;
import br.org.edu.ifrn.LojaCarro.model.Usuario;
import br.org.edu.ifrn.LojaCarro.repository.AgendamentoRepository;
import br.org.edu.ifrn.LojaCarro.repository.CarroRepository;
import br.org.edu.ifrn.LojaCarro.repository.UsuarioRepository;
import br.org.edu.ifrn.LojaCarro.security.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// sobe a aplicação inteira, mas usando o H2 no lugar do MySQL
@SpringBootTest
@AutoConfigureMockMvc
// cada teste roda numa transação e no final ela é desfeita, então um teste não suja o outro
@Transactional
class IntegracaoTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private CarroRepository carroRepository;
    @Autowired private AgendamentoRepository agendamentoRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    // salva um usuário direto no banco pra usar nos testes
    private Usuario criarUsuario(String nome, String perfil) {
        Usuario usuario = new Usuario();
        usuario.setNome(nome);
        usuario.setEmail(nome + "@teste.com");
        usuario.setSenha(passwordEncoder.encode("123456"));
        usuario.setPerfil(perfil);
        return usuarioRepository.save(usuario);
    }

    // salva um carro direto no banco
    private Carro criarCarro(String modelo, String situacao) {
        Carro carro = new Carro();
        carro.setMarca("Toyota");
        carro.setModelo(modelo);
        carro.setAno(2024);
        carro.setAnofabricacao(2024);
        carro.setCor("Prata");
        carro.setQuilometragem(0);
        carro.setTipoCombustivel("Flex");
        carro.setTipoTransmissao("Automático");
        carro.setPreco(120000.0);
        carro.setSituacao(situacao);
        return carroRepository.save(carro);
    }

    // gera o token do usuário pra mandar no header Authorization
    private String bearer(Usuario usuario) {
        return "Bearer " + jwtService.generateToken(usuario);
    }

    // transforma a resposta em JSON pra eu conseguir ler os campos
    private JsonNode json(MvcResult resultado) throws Exception {
        return objectMapper.readTree(resultado.getResponse().getContentAsString());
    }

    // pego a próxima segunda às 14h, assim a data é futura e a loja está aberta
    private LocalDateTime horarioFuturo() {
        LocalDate segunda = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        return LocalDateTime.of(segunda, LocalTime.of(14, 0));
    }

    // monta o JSON do agendamento
    private String corpoAgendamento(Long idCarro, LocalDateTime dataHora) {
        return "{\"idCarro\":" + idCarro
                + ",\"dataHora\":\"" + dataHora + "\""
                + ",\"observacao\":\"Test drive integrado\"}";
    }

    // procura o horário na lista que veio da API
    private boolean horarioDisponivel(JsonNode resposta, LocalDateTime horario) {
        for (JsonNode item : resposta.get("horarios")) {
            if (item.get("dataHora").asText().startsWith(horario.toString())) {
                return item.get("disponivel").asBoolean();
            }
        }
        fail("Horário " + horario + " não apareceu na resposta");
        return false;
    }

    @Test
    void deveCadastrarVeiculoViaEndpoint() throws Exception {
        // preciso de um admin porque só ele pode cadastrar carro
        Usuario admin = criarUsuario("admin-integracao", "ADMIN");

        String corpo = """
                {
                  "marca": "Chevrolet",
                  "modelo": "Onix",
                  "anofabricacao": 2024,
                  "ano": 2024,
                  "cor": "Prata",
                  "quilometragem": 0,
                  "tipoCombustivel": "Flex",
                  "tipoTransmissao": "Automática",
                  "preco": 95000.0,
                  "descricao": "Carro usado no teste",
                  "situacao": "DISPONIVEL",
                  "fotografiaPrincipal": "onix.jpg"
                }
                """;

        mockMvc.perform(post("/carro/salvar")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.modelo").value("Onix"))
                .andExpect(jsonPath("$.preco").value(95000.0));

        // confiro se o carro foi salvo no banco
        assertNotNull(carroRepository.findFirstByModelo("Onix").orElse(null),
                "O veículo deve ter sido salvo no banco de teste");
    }

    @Test
    void deveRejeitarCadastroComDadosInvalidos() throws Exception {
        Usuario admin = criarUsuario("admin-invalido", "ADMIN");

        // modelo vazio e preço negativo: o backend tem que recusar com 400
        mockMvc.perform(post("/carro/salvar")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"marca\":\"Chevrolet\",\"modelo\":\"\",\"cor\":\"\",\"preco\":-100}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro").value("O modelo do carro não pode estar vazio."));

        // e nada pode ter sido salvo
        assertTrue(carroRepository.findAll().isEmpty());
    }

    @Test
    void deveFazerLoginERetornarTokenJwtValido() throws Exception {
        criarUsuario("joao-integracao", "CLIENTE");

        MvcResult resultado = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"joao-integracao@teste.com\",\"senha\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.perfil").value("CLIENTE"))
                .andExpect(jsonPath("$.nome").value("joao-integracao"))
                .andExpect(jsonPath("$.email").value("joao-integracao@teste.com"))
                .andReturn();

        String token = json(resultado).get("token").asText();

        // confiro se o token voltou válido e com o e-mail certo
        assertFalse(token.isBlank());
        assertTrue(jwtService.isValid(token));
        assertEquals("joao-integracao@teste.com", jwtService.extractEmail(token));
    }

    @Test
    void deveNegarAcessoAsRotasProtegidasSemToken() throws Exception {
        // rota protegida sem token tem que dar 401
        mockMvc.perform(post("/carro/salvar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro").value("Não autenticado. Envie o token Bearer."));

        mockMvc.perform(get("/agendamento/meus"))
                .andExpect(status().isUnauthorized());

        // a listagem de carros é pública
        mockMvc.perform(get("/carro/listarCarros"))
                .andExpect(status().isOk());
    }

    @Test
    void deveNegarCadastroDeVeiculoAoCliente() throws Exception {
        Usuario cliente = criarUsuario("cliente-sem-permissao", "CLIENTE");

        // cliente não pode cadastrar carro
        mockMvc.perform(post("/carro/salvar")
                        .header("Authorization", bearer(cliente))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"modelo\":\"Onix\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.erro").value("Acesso negado para o seu perfil."));
    }

    @Test
    void deveImpedirAgendamentoEmHorarioJaOcupado() throws Exception {
        Carro corolla = criarCarro("Corolla", "DISPONIVEL");
        Usuario cliente = criarUsuario("cliente-conflito", "CLIENTE");
        String corpo = corpoAgendamento(corolla.getId(), horarioFuturo());

        // o primeiro agendamento dá certo
        mockMvc.perform(post("/agendamento")
                        .header("Authorization", bearer(cliente))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDENTE"));

        // o segundo, no mesmo horário, tem que dar 409
        mockMvc.perform(post("/agendamento")
                        .header("Authorization", bearer(cliente))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro")
                        .value("Este veículo já possui um test drive nesse horário."));

        // e só pode ter um agendamento salvo
        assertEquals(1, agendamentoRepository.count());
    }

    @Test
    void deveCancelarAgendamentoELiberarOHorario() throws Exception {
        Carro corolla = criarCarro("Corolla", "DISPONIVEL");
        Usuario cliente = criarUsuario("cliente-cancelamento", "CLIENTE");
        LocalDateTime horario = horarioFuturo();
        String token = bearer(cliente);

        MvcResult criado = mockMvc.perform(post("/agendamento")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoAgendamento(corolla.getId(), horario)))
                .andExpect(status().isCreated())
                .andReturn();

        // pego o id do agendamento que foi criado
        Long id = json(criado).get("id").asLong();

        String urlDisponibilidade = "/agendamento/disponibilidade?carro="
                + corolla.getId() + "&data=" + horario.toLocalDate();

        // antes de cancelar, 14h está ocupado
        MvcResult ocupado = mockMvc.perform(get(urlDisponibilidade).header("Authorization", token))
                .andExpect(status().isOk())
                .andReturn();
        assertFalse(horarioDisponivel(json(ocupado), horario));

        mockMvc.perform(patch("/agendamento/" + id + "/cancelar")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADO"));

        // depois de cancelar, 14h fica livre
        MvcResult liberado = mockMvc.perform(get(urlDisponibilidade).header("Authorization", token))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(horarioDisponivel(json(liberado), horario));

        // e o mesmo horário pode ser agendado de novo
        mockMvc.perform(post("/agendamento")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoAgendamento(corolla.getId(), horario)))
                .andExpect(status().isCreated());
    }

    @Test
    void deveRejeitarAgendamentoDeVeiculoVendido() throws Exception {
        Carro vendido = criarCarro("CorollaVendido", "VENDIDO");
        Usuario cliente = criarUsuario("cliente-vendido", "CLIENTE");

        // carro vendido não pode ser agendado
        mockMvc.perform(post("/agendamento")
                        .header("Authorization", bearer(cliente))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoAgendamento(vendido.getId(), horarioFuturo())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro")
                        .value("Este veículo não está disponível para test drive."));
    }

    @Test
    void deveListarAgendamentosDoClienteAutenticado() throws Exception {
        Carro corolla = criarCarro("Corolla", "DISPONIVEL");
        Usuario cliente = criarUsuario("cliente-listagem", "CLIENTE");
        String token = bearer(cliente);

        mockMvc.perform(post("/agendamento")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoAgendamento(corolla.getId(), horarioFuturo())))
                .andExpect(status().isCreated());

        // o cliente vê só os agendamentos dele
        mockMvc.perform(get("/agendamento/meus").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cliente").value("cliente-listagem"))
                .andExpect(jsonPath("$[0].status").value("PENDENTE"));
    }

    @Test
    void devePermitirQueAdminConsulteTodosOsAgendamentos() throws Exception {
        Carro corolla = criarCarro("Corolla", "DISPONIVEL");
        Usuario cliente = criarUsuario("cliente-admin", "CLIENTE");
        Usuario admin = criarUsuario("admin-admin", "ADMIN");

        mockMvc.perform(post("/agendamento")
                        .header("Authorization", bearer(cliente))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoAgendamento(corolla.getId(), horarioFuturo())))
                .andExpect(status().isCreated());

        // o admin vê todos
        mockMvc.perform(get("/agendamento").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cliente").value("cliente-admin"));
    }
}
