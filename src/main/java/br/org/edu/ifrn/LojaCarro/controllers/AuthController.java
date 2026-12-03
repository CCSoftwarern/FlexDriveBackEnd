package br.org.edu.ifrn.LojaCarro.controllers;

import br.org.edu.ifrn.LojaCarro.model.Usuario;
import br.org.edu.ifrn.LojaCarro.repository.UsuarioRepository;
import br.org.edu.ifrn.LojaCarro.security.JwtService;
import br.org.edu.ifrn.LojaCarro.services.LogService;
import br.org.edu.ifrn.LojaCarro.services.LoginAttemptService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private static final java.util.regex.Pattern EMAIL_PATTERN =
            java.util.regex.Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private LoginAttemptService loginAttemptService;
    @Autowired private LogService logService;

    /** Login usa somente e-mail — o nome de usuário não é mais aceito como identificador. */
    public record LoginRequest(String email, String senha) {}

    public record RegistroRequest(
            @NotBlank(message = "Informe o nome.")
            @Size(min = 2, max = 80, message = "O nome deve ter entre 2 e 80 caracteres.")
            String nome,

            @NotBlank(message = "Informe o e-mail.")
            @Email(message = "Informe um e-mail válido.")
            @Size(max = 254, message = "E-mail muito longo.")
            @Pattern(regexp = "^\\S+$", message = "O e-mail não pode conter espaços.")
            String email,

            @NotBlank(message = "Informe a senha.")
            @Size(min = 6, max = 72, message = "A senha deve ter entre 6 e 72 caracteres.")
            String senha) {}

    public record TokenResponse(String token, String tipo, String perfil, String nome, String email) {}

    @PostMapping("/register")
    public ResponseEntity<String> register(@Valid @RequestBody RegistroRequest req) {
        String nome = req.nome() == null ? "" : req.nome().trim();
        String email = normalizar(req.email());

        if (nome.isEmpty() || !emailValido(email)) {
            return ResponseEntity.badRequest()
                    .body("Informe nome e e-mail válidos.");
        }
        if (usuarioRepository.existsByEmail(email)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("E-mail já cadastrado.");
        }
        if (usuarioRepository.existsByNome(nome)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("Nome já cadastrado.");
        }

        Usuario u = new Usuario();
        u.setNome(nome);
        u.setEmail(email);
        u.setSenha(passwordEncoder.encode(req.senha()));
        u.setPerfil("CLIENTE");
        Usuario salvo = usuarioRepository.save(u);

        logService.registrar("REGISTRAR_USUARIO", null, salvo.getId(),
                Map.of("nome", nome, "email", email));

        return ResponseEntity.status(HttpStatus.CREATED).body("Cliente cadastrado.");
    }

    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@RequestBody LoginRequest req, HttpServletRequest request) {
        String emailBruto = req.email() == null ? "" : req.email();
        String email = normalizar(emailBruto);
        String chave = LoginAttemptService.chave(ip(request), email);

        // bloqueia força bruta antes de gastar CPU com BCrypt
        loginAttemptService.garantirPermissao(chave);

        String senha = req.senha() == null ? "" : req.senha();
        boolean senhaMuitoLonga = senha.length() > 72;
        String senhaParaTeste = senhaMuitoLonga ? "" : senha;

        boolean emailInvalido = email.length() > 254
                || contemEspaco(email) // espaços internos; as pontas já foram aparadas
                || !emailValido(email);
        boolean semSenha = senha.isBlank() || senhaMuitoLonga;
        boolean credenciaisInvalidas = emailInvalido || semSenha;

        Usuario u = credenciaisInvalidas
                ? null
                : usuarioRepository.findByEmail(email).orElse(null);

        // quando o e-mail não existe, compara com um hash falso para não vazar presença pelo tempo
        boolean senhaOk = passwordEncoder.matches(
                senhaParaTeste,
                u == null ? hashFalso() : u.getSenha());

        if (credenciaisInvalidas || u == null || !senhaOk) {
            loginAttemptService.registrarFalha(chave);
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "E-mail ou senha inválidos.");
        }

        loginAttemptService.limpar(chave);

        logService.registrar("LOGIN", null, u.getId(), Map.of("email", u.getEmail()));

        return ResponseEntity.ok(new TokenResponse(
                jwtService.generateToken(u), "Bearer", u.getPerfil(), u.getNome(), u.getEmail()));
    }

    private volatile String hashFalso;

    private String hashFalso() {
        String hash = hashFalso;
        if (hash == null) {
            synchronized (this) {
                hash = hashFalso;
                if (hash == null) {
                    hashFalso = hash = passwordEncoder.encode("senha-inexistente");
                }
            }
        }
        return hash;
    }

    private String normalizar(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private boolean contemEspaco(String texto) {
        return texto != null && texto.chars().anyMatch(Character::isWhitespace);
    }

    private boolean emailValido(String email) {
        if (email == null || email.length() > 254 || !EMAIL_PATTERN.matcher(email).matches()) {
            return false;
        }
        String local = email.substring(0, email.indexOf('@'));
        return local.length() <= 64
                && !local.startsWith(".")
                && !local.endsWith(".")
                && !local.contains("..");
    }

    private String ip(HttpServletRequest request) {
        return request == null ? "-" : request.getRemoteAddr();
    }
}
