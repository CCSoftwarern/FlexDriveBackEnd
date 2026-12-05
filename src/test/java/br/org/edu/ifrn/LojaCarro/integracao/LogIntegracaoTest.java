package br.org.edu.ifrn.LojaCarro.integracao;

import br.org.edu.ifrn.LojaCarro.model.Log;
import br.org.edu.ifrn.LojaCarro.model.Usuario;
import br.org.edu.ifrn.LojaCarro.repository.LogRepository;
import br.org.edu.ifrn.LojaCarro.repository.UsuarioRepository;
import br.org.edu.ifrn.LojaCarro.security.JwtService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Testa o endpoint que o consumidor futuro vai chamar para gravar o log.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LogIntegracaoTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private LogRepository logRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private JwtService jwtService;
    @Autowired private PasswordEncoder passwordEncoder;

    private String basic(String usuario, String senha) {
        String par = usuario + ":" + senha;
        return "Basic " + Base64.getEncoder()
                .encodeToString(par.getBytes(StandardCharsets.UTF_8));
    }

    private String corpo(String horario, Long idCarro, Long idUsuario, String operacao) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "horario", horario,
                "id_carro", idCarro,
                "id_usuario", idUsuario,
                "operacao", operacao,
                "parametros", "{\"modelo\":\"Onix\"}"));
    }

    private String token(String perfil) {
        Usuario u = new Usuario();
        u.setNome("log-" + perfil.toLowerCase());
        u.setEmail("log-" + perfil.toLowerCase() + "@teste.com");
        u.setSenha(passwordEncoder.encode("123456"));
        u.setPerfil(perfil);
        u = usuarioRepository.save(u);
        return "Bearer " + jwtService.generateToken(u);
    }

    private void salvarLog(String horario, String operacao) {
        Log l = new Log();
        l.setHorario(LocalDateTime.parse(horario));
        l.setIdUsuario(1L);
        l.setIdCarro(7L);
        l.setOperacao(operacao);
        l.setParametros("{}");
        logRepository.save(l);
    }

    @Test
    void deveGravarLogComUsuarioESenha() throws Exception {
        mockMvc.perform(post("/log")
                        .header("Authorization", basic("aluno", "12345"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("2026-12-03T10:00:00", 7L, 2L, "CRIAR_CARRO")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.id_carro").value(7))
                .andExpect(jsonPath("$.id_usuario").value(2))
                .andExpect(jsonPath("$.operacao").value("CRIAR_CARRO"))
                .andExpect(jsonPath("$.parametros").value("{\"modelo\":\"Onix\"}"));

        assertEquals(1, logRepository.count());

        Log salvo = logRepository.findAll().get(0);
        assertEquals(7L, salvo.getIdCarro());
        assertEquals(2L, salvo.getIdUsuario());
        assertEquals("CRIAR_CARRO", salvo.getOperacao());
    }

    @Test
    void deveRecusarSemAutenticacao() throws Exception {
        mockMvc.perform(post("/log")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("2026-12-03T10:00:00", 7L, 2L, "CRIAR_CARRO")))
                .andExpect(status().isUnauthorized());

        assertEquals(0, logRepository.count());
    }

    @Test
    void deveRecusarSenhaErrada() throws Exception {
        mockMvc.perform(post("/log")
                        .header("Authorization", basic("aluno", "senha-errada"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("2026-12-03T10:00:00", 7L, 2L, "CRIAR_CARRO")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deveRecusarOperacaoVazia() throws Exception {
        mockMvc.perform(post("/log")
                        .header("Authorization", basic("aluno", "12345"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("2026-12-03T10:00:00", 7L, 2L, " ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro").exists());
    }

    @Test
    void deveListarLogsComTokenAdmin() throws Exception {
        salvarLog("2026-12-03T09:00:00", "LOGIN");
        salvarLog("2026-12-03T10:00:00", "CRIAR_CARRO");

        mockMvc.perform(get("/log")
                        .header("Authorization", token("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].operacao").value("CRIAR_CARRO"))
                .andExpect(jsonPath("$[1].operacao").value("LOGIN"));
    }

    @Test
    void deveRecusarListagemSemToken() throws Exception {
        mockMvc.perform(get("/log"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deveRecusarListagemComTokenDeCliente() throws Exception {
        mockMvc.perform(get("/log")
                        .header("Authorization", token("CLIENTE")))
                .andExpect(status().isForbidden());
    }
}
