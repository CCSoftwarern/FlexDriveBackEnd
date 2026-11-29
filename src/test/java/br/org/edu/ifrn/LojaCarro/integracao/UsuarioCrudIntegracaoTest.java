package br.org.edu.ifrn.LojaCarro.integracao;

import br.org.edu.ifrn.LojaCarro.model.Agendamento;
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

import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UsuarioCrudIntegracaoTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private CarroRepository carroRepository;
    @Autowired private AgendamentoRepository agendamentoRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private Usuario criarUsuario(String nome, String perfil) {
        Usuario usuario = new Usuario();
        usuario.setNome(nome);
        usuario.setEmail(nome + "@teste.com");
        usuario.setSenha(passwordEncoder.encode("123456"));
        usuario.setPerfil(perfil);
        return usuarioRepository.save(usuario);
    }

    private String bearer(Usuario usuario) {
        return "Bearer " + jwtService.generateToken(usuario);
    }

    private String corpo(String nome, String email, String senha) throws Exception {
        return objectMapper.writeValueAsString(
                Map.of("nome", nome, "email", email, "senha", senha));
    }

    private JsonNode json(MvcResult resultado) throws Exception {
        return objectMapper.readTree(resultado.getResponse().getContentAsString());
    }

    @Test
    void adminTrocaSenhaDoClienteComHashEClienteConsegueLogar() throws Exception {
        Usuario admin = criarUsuario("admin-crud", "ADMIN");
        Usuario cliente = criarUsuario("cliente-crud", "CLIENTE");

        MvcResult resultado = mockMvc.perform(put("/usuario/update/" + cliente.getId())
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("cliente-crud", "cliente-crud@teste.com", "senha123")))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode resposta = json(resultado);
        assertEquals("cliente-crud", resposta.get("nome").asText());
        assertEquals("CLIENTE", resposta.get("perfil").asText());
        assertFalse(resposta.has("senha"), "a senha nunca pode ser devolvida");

        Usuario salvo = usuarioRepository.findById(cliente.getId()).orElseThrow();
        assertNotEquals("senha123", salvo.getSenha());
        assertTrue(passwordEncoder.matches("senha123", salvo.getSenha()));

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("ignorado", "cliente-crud@teste.com", "senha123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfil").value("CLIENTE"));
    }

    @Test
    void clienteNaoConsegueAcessarCrudDeUsuarios() throws Exception {
        Usuario cliente = criarUsuario("cliente-sem-acesso", "CLIENTE");

        mockMvc.perform(get("/usuario/clientes")
                        .header("Authorization", bearer(cliente)))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/usuario/update/1")
                        .header("Authorization", bearer(cliente))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("outro", "outro@teste.com", "")))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/usuario/delete/1")
                        .header("Authorization", bearer(cliente)))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminAtualizaClienteSemTrocarSenhaQuandoSenhaVemVazia() throws Exception {
        Usuario admin = criarUsuario("admin-edicao", "ADMIN");
        Usuario cliente = criarUsuario("cliente-edicao", "CLIENTE");
        String senhaAntiga = cliente.getSenha();

        mockMvc.perform(put("/usuario/update/" + cliente.getId())
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("cliente-editado", "editado@teste.com", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("cliente-editado"))
                .andExpect(jsonPath("$.email").value("editado@teste.com"));

        Usuario atualizado = usuarioRepository.findById(cliente.getId()).orElseThrow();
        assertEquals(senhaAntiga, atualizado.getSenha());
        assertEquals("CLIENTE", atualizado.getPerfil());
    }

    @Test
    void adminExcluiClienteJuntoComSeusAgendamentos() throws Exception {
        Usuario admin = criarUsuario("admin-exclusao", "ADMIN");
        Usuario cliente = criarUsuario("cliente-exclusao", "CLIENTE");
        Carro carro = criarCarro("Corolla");

        Agendamento agendamento = new Agendamento();
        agendamento.setUsuario(cliente);
        agendamento.setCarro(carro);
        agendamento.setDataHora(LocalDateTime.now().plusDays(3));
        agendamento.setStatus("PENDENTE");
        agendamentoRepository.save(agendamento);

        mockMvc.perform(delete("/usuario/delete/" + cliente.getId())
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isNoContent());

        assertTrue(usuarioRepository.findById(cliente.getId()).isEmpty());
        assertTrue(agendamentoRepository.findByUsuarioIdOrderByDataHoraDesc(cliente.getId()).isEmpty());
    }

    @Test
    void naoPermiteEditarClienteParaEmailDuplicado() throws Exception {
        Usuario admin = criarUsuario("admin-duplicado", "ADMIN");
        criarUsuario("cliente-duplicado", "CLIENTE");
        Usuario outro = criarUsuario("outro-cliente", "CLIENTE");

        mockMvc.perform(put("/usuario/update/" + outro.getId())
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("outro-cliente", "cliente-duplicado@teste.com", "")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro").value("E-mail já cadastrado."));
    }

    private Carro criarCarro(String modelo) {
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
        carro.setSituacao("DISPONIVEL");
        return carroRepository.save(carro);
    }
}
