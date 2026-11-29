package br.org.edu.ifrn.LojaCarro.services;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limita tentativas de login para dificultar força bruta.
 * Guarda as falhas em memória, por IP + e-mail, durante 15 minutos.
 */
@Service
public class LoginAttemptService {

    private static final int MAX_FALHAS = 5;
    private static final Duration JANELA = Duration.ofMinutes(15);

    private final ConcurrentHashMap<String, Deque<Instant>> tentativas = new ConcurrentHashMap<>();

    /** Chave estável e limitada para não permitir chaves gigantes vindas do input. */
    public static String chave(String ip, String email) {
        String identificador = email == null ? "-" : email.trim().toLowerCase();
        if (identificador.length() > 254) {
            identificador = identificador.substring(0, 254);
        }
        return (ip == null ? "-" : ip) + "|" + identificador;
    }

    /** Bloqueia depois de 5 falhas na janela. Chamado antes de verificar a senha. */
    public void garantirPermissao(String chave) {
        Deque<Instant> falhas = tentativas.get(chave);
        if (falhas == null) {
            return;
        }

        removerAntigas(falhas);
        if (falhas.size() >= MAX_FALHAS) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Muitas tentativas de login. Tente novamente em alguns minutos.");
        }
    }

    public void registrarFalha(String chave) {
        tentativas.compute(chave, (k, falhas) -> {
            Deque<Instant> lista = falhas == null ? new ArrayDeque<>() : falhas;
            removerAntigas(lista);
            lista.add(Instant.now());
            return lista;
        });
    }

    public void limpar(String chave) {
        tentativas.remove(chave);
    }

    private void removerAntigas(Deque<Instant> falhas) {
        Instant limite = Instant.now().minus(JANELA);
        while (!falhas.isEmpty() && falhas.peekFirst().isBefore(limite)) {
            falhas.pollFirst();
        }
    }
}
