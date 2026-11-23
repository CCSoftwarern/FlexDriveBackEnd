package br.org.edu.ifrn.LojaCarro.controllers;

import br.org.edu.ifrn.LojaCarro.model.Usuario;
import br.org.edu.ifrn.LojaCarro.services.UsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/usuario")
public class UsuarioController {

    @Autowired
    private UsuarioService usuarioService;

    public record ClienteResponse(Long id, String nome) {}

    @GetMapping("/listar")
    public ResponseEntity<List<Usuario>> pesquisarTodosCarros() {
        List<Usuario> usuarios = usuarioService.listar();
        return ResponseEntity.ok(usuarios);
    }

    /** ADMIN: clientes (perfil CLIENTE) disponíveis para agendamento. */
    @GetMapping("/clientes")
    public ResponseEntity<List<ClienteResponse>> listarClientes() {
        List<ClienteResponse> clientes = usuarioService.listarClientes()
                .stream()
                .map(u -> new ClienteResponse(u.getId(), u.getNome()))
                .toList();

        return ResponseEntity.ok(clientes);
    }

    @GetMapping("/findById/{id}")
    public ResponseEntity<Usuario> findById(@PathVariable Long id) {
        Usuario usuario = usuarioService.findById(id);
        return ResponseEntity.ok(usuario);
    }

    @PostMapping("/salvar")
    public ResponseEntity<Usuario> salvarCarro(@RequestBody Usuario c) {
        Usuario savedCarro = usuarioService.save(c);
        return ResponseEntity.ok(savedCarro);
    }

    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Void> deleteUsuario(@PathVariable Long id) {
        usuarioService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/update/{id}")
    public ResponseEntity<Usuario> atualizarUsuario(@PathVariable Long id, @RequestBody Usuario u) {
        u.setId(id);
        Usuario updatedUsuario = usuarioService.update(u, id);
        return ResponseEntity.ok(updatedUsuario);
    }
}
