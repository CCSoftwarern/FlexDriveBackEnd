package br.org.edu.ifrn.LojaCarro.controllers;

import br.org.edu.ifrn.LojaCarro.model.Usuario;
import br.org.edu.ifrn.LojaCarro.repository.UsuarioRepository;
import br.org.edu.ifrn.LojaCarro.security.JwtService;
import br.org.edu.ifrn.LojaCarro.services.LogService;
import br.org.edu.ifrn.LojaCarro.services.LoginAttemptService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock private UsuarioRepository usuarioRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;
    @Mock private LoginAttemptService loginAttemptService;
    @Mock private LogService logService;

    @InjectMocks private AuthController authController;

    private Usuario usuario(String nome, String perfil) {
        Usuario usuario = new Usuario();
        usuario.setId(1L);
        usuario.setNome(nome);
        usuario.setEmail(nome + "@flexdrive.com");
        usuario.setSenha("hash-bcrypt");
        usuario.setPerfil(perfil);
        return usuario;
    }

    @Test
    void deveAutenticarUsuarioComSucesso() {
        Usuario admin = usuario("admin", "ADMIN");

        when(usuarioRepository.findByEmail("admin@flexdrive.com")).thenReturn(Optional.of(admin));
        when(passwordEncoder.matches("admin123", "hash-bcrypt")).thenReturn(true);
        when(jwtService.generateToken(admin)).thenReturn("token-jwt");

        ResponseEntity<AuthController.TokenResponse> resposta = authController.login(
                new AuthController.LoginRequest("admin@flexdrive.com", "admin123"), null);

        assertEquals(HttpStatus.OK, resposta.getStatusCode());
        assertNotNull(resposta.getBody());
        assertEquals("token-jwt", resposta.getBody().token());
        assertEquals("Bearer", resposta.getBody().tipo());
        assertEquals("ADMIN", resposta.getBody().perfil());
        assertEquals("admin", resposta.getBody().nome());
        assertEquals("admin@flexdrive.com", resposta.getBody().email());
        verify(loginAttemptService).limpar("-|admin@flexdrive.com");
        verify(loginAttemptService, never()).registrarFalha(anyString());
    }

    @Test
    void deveNormalizarEmailComMaiusculasEEspacos() {
        Usuario admin = usuario("admin", "ADMIN");

        when(usuarioRepository.findByEmail("admin@flexdrive.com")).thenReturn(Optional.of(admin));
        when(passwordEncoder.matches("admin123", "hash-bcrypt")).thenReturn(true);
        when(jwtService.generateToken(admin)).thenReturn("token-jwt");

        ResponseEntity<AuthController.TokenResponse> resposta = authController.login(
                new AuthController.LoginRequest("  ADMIN@FlexDrive.com  ", "admin123"), null);

        assertEquals(HttpStatus.OK, resposta.getStatusCode());
        verify(usuarioRepository).findByEmail("admin@flexdrive.com");
    }

    @Test
    void deveRejeitarSenhaIncorreta() {
        when(usuarioRepository.findByEmail("admin@flexdrive.com"))
                .thenReturn(Optional.of(usuario("admin", "ADMIN")));
        when(passwordEncoder.matches("errada", "hash-bcrypt")).thenReturn(false);

        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> authController.login(
                        new AuthController.LoginRequest("admin@flexdrive.com", "errada"), null));

        assertEquals(HttpStatus.UNAUTHORIZED, erro.getStatusCode());
        assertTrue(erro.getReason().contains("inválidos"));
        verify(jwtService, never()).generateToken(any(Usuario.class));
        verify(loginAttemptService).registrarFalha("-|admin@flexdrive.com");
    }

    @Test
    void deveRejeitarUsuarioInexistenteComMensagemGenerica() {
        when(usuarioRepository.findByEmail("ninguem@flexdrive.com")).thenReturn(Optional.empty());

        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> authController.login(
                        new AuthController.LoginRequest("ninguem@flexdrive.com", "123456"), null));

        assertEquals(HttpStatus.UNAUTHORIZED, erro.getStatusCode());
        assertEquals("E-mail ou senha inválidos.", erro.getReason());
        // compara com hash falso para não vazar a existência do e-mail pelo tempo de resposta
        verify(passwordEncoder).matches(eq("123456"), nullable(String.class));
        verify(jwtService, never()).generateToken(any(Usuario.class));
    }

    @Test
    void deveRejeitarEmailComEspacosNoLogin() {
        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> authController.login(
                        new AuthController.LoginRequest("admin @flexdrive.com", "123456"), null));

        assertEquals(HttpStatus.UNAUTHORIZED, erro.getStatusCode());
        verify(usuarioRepository, never()).findByEmail(anyString());
        verify(jwtService, never()).generateToken(any(Usuario.class));
    }

    @Test
    void deveRejeitarSqlInjectionNoLogin() {
        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> authController.login(
                        new AuthController.LoginRequest("' OR 1=1 --", "123456"), null));

        assertEquals(HttpStatus.UNAUTHORIZED, erro.getStatusCode());
        assertEquals("E-mail ou senha inválidos.", erro.getReason());
        verify(usuarioRepository, never()).findByEmail(anyString());
        verify(jwtService, never()).generateToken(any(Usuario.class));
    }

    @Test
    void deveBloquearAposCincoFalhas() {
        doThrow(new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Muitas tentativas."))
                .when(loginAttemptService).garantirPermissao("-|admin@flexdrive.com");

        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> authController.login(
                        new AuthController.LoginRequest("admin@flexdrive.com", "123456"), null));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, erro.getStatusCode());
        verify(usuarioRepository, never()).findByEmail(anyString());
        verify(passwordEncoder, never()).matches(anyString(), anyString());
    }

    @Test
    void deveRegistrarNovoClienteComPerfilCliente() {
        when(usuarioRepository.existsByEmail("joao@flexdrive.com")).thenReturn(false);
        when(usuarioRepository.existsByNome("joao")).thenReturn(false);
        when(passwordEncoder.encode("123456")).thenReturn("hash-bcrypt");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            u.setId(5L);
            return u;
        });

        ResponseEntity<String> resposta = authController.register(
                new AuthController.RegistroRequest("joao", "joao@flexdrive.com", "123456"));

        assertEquals(HttpStatus.CREATED, resposta.getStatusCode());

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());

        Usuario salvo = captor.getValue();
        assertEquals("joao", salvo.getNome());
        assertEquals("joao@flexdrive.com", salvo.getEmail());
        assertEquals("CLIENTE", salvo.getPerfil());
        assertEquals("hash-bcrypt", salvo.getSenha());
    }

    @Test
    void deveRejeitarEmailJaCadastrado() {
        when(usuarioRepository.existsByEmail("joao@flexdrive.com")).thenReturn(true);

        ResponseEntity<String> resposta = authController.register(
                new AuthController.RegistroRequest("joao", "joao@flexdrive.com", "123456"));

        assertEquals(HttpStatus.CONFLICT, resposta.getStatusCode());
        assertEquals("E-mail já cadastrado.", resposta.getBody());
        verify(usuarioRepository, never()).save(any(Usuario.class));
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    void deveRejeitarNomeJaCadastrado() {
        when(usuarioRepository.existsByEmail("joao@flexdrive.com")).thenReturn(false);
        when(usuarioRepository.existsByNome("joao")).thenReturn(true);

        ResponseEntity<String> resposta = authController.register(
                new AuthController.RegistroRequest("joao", "joao@flexdrive.com", "123456"));

        assertEquals(HttpStatus.CONFLICT, resposta.getStatusCode());
        assertEquals("Nome já cadastrado.", resposta.getBody());
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void deveRejeitarEmailInvalido() {
        ResponseEntity<String> resposta = authController.register(
                new AuthController.RegistroRequest("joao", "joao-sem-arroba", "123456"));

        assertEquals(HttpStatus.BAD_REQUEST, resposta.getStatusCode());
        assertEquals("Informe nome e e-mail válidos.", resposta.getBody());
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }
}
