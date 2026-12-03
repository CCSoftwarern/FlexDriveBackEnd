package br.org.edu.ifrn.LojaCarro.services;

import br.org.edu.ifrn.LojaCarro.dto.ClienteResponse;
import br.org.edu.ifrn.LojaCarro.dto.EditarClienteRequest;
import br.org.edu.ifrn.LojaCarro.model.Usuario;
import br.org.edu.ifrn.LojaCarro.repository.AgendamentoRepository;
import br.org.edu.ifrn.LojaCarro.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;

@Service
public class UsuarioService {

    private static final String PERFIL_CLIENTE = "CLIENTE";

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private AgendamentoRepository agendamentoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private LogService logService;

    /** Usuários com perfil CLIENTE — os clientes que o ADMIN gerencia. */
    public List<ClienteResponse> listarClientes() {
        return usuarioRepository.findByPerfilOrderByNomeAsc(PERFIL_CLIENTE)
                .stream()
                .map(this::paraResponse)
                .toList();
    }

    /** Lista geral (somente ADMIN consegue chamar o endpoint). */
    public List<ClienteResponse> listar() {
        return usuarioRepository.findAll()
                .stream()
                .map(this::paraResponse)
                .toList();
    }

    public ClienteResponse findById(Long id) {
        return paraResponse(buscarCliente(id));
    }

    public ClienteResponse atualizar(Long id, EditarClienteRequest req) {
        Usuario usuario = buscarCliente(id);
        String nome = req.nome().trim();
        String email = normalizarEmail(req.email());

        validarDuplicados(nome, email, id);

        usuario.setNome(nome);
        usuario.setEmail(email);

        // senha em branco = mantém a atual
        if (req.senha() != null && !req.senha().isBlank()) {
            usuario.setSenha(passwordEncoder.encode(req.senha()));
        }

        Usuario salvo = usuarioRepository.save(usuario);

        Map<String, Object> parametros = new HashMap<>();
        parametros.put("id", salvo.getId());
        parametros.put("nome", salvo.getNome());
        parametros.put("email", salvo.getEmail());
        logService.registrar("ATUALIZAR_USUARIO", null, parametros);

        return paraResponse(salvo);
    }

    /** Remove o cliente e, para não quebrar a FK, também seus agendamentos. */
    @Transactional
    public void excluir(Long id) {
        Usuario usuario = buscarCliente(id);
        agendamentoRepository.deleteAll(
                agendamentoRepository.findByUsuarioIdOrderByDataHoraDesc(id));
        usuarioRepository.delete(usuario);

        logService.registrar("EXCLUIR_USUARIO", null, Map.of("id", id));
    }

    private Usuario buscarCliente(Long id) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Cliente não encontrado."));

        // nem ADMIN deve alterar/excluir outro perfil pela tela de clientes
        if (!PERFIL_CLIENTE.equalsIgnoreCase(usuario.getPerfil())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Só é possível gerenciar usuários com perfil CLIENTE.");
        }
        return usuario;
    }

    private void validarDuplicados(String nome, String email, Long id) {
        if (usuarioRepository.existsByNomeIgnoreCaseAndIdNot(nome, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Nome já cadastrado.");
        }
        if (usuarioRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "E-mail já cadastrado.");
        }
    }

    private String normalizarEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private ClienteResponse paraResponse(Usuario usuario) {
        return new ClienteResponse(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getPerfil());
    }
}
