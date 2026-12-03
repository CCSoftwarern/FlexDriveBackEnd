package br.org.edu.ifrn.LojaCarro.config;

import br.org.edu.ifrn.LojaCarro.model.Usuario;
import br.org.edu.ifrn.LojaCarro.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class UsuarioPadraoConfig implements CommandLineRunner {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        criarSeNaoExistir("Administrador", "admin@flexdrive.com", "admin123", "ADMIN");
        criarSeNaoExistir("Clienteadmin@flexdrive.com Demo", "cliente@flexdrive.com", "cliente123", "CLIENTE");
    }

    private void criarSeNaoExistir(String nome, String email, String senha, String perfil) {
        if (usuarioRepository.existsByEmail(email)) {
            System.out.println("Usuário padrão já existe: " + email);
            return;
        }

        Usuario u = new Usuario();
        u.setNome(nome);
        u.setEmail(email);
        u.setSenha(passwordEncoder.encode(senha));
        u.setPerfil(perfil);
        usuarioRepository.save(u);

        System.out.println("Usuário padrão criado: " + email + " (" + perfil + ")");
    }
}