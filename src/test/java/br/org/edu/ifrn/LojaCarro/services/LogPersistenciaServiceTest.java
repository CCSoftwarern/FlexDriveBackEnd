package br.org.edu.ifrn.LojaCarro.services;

import br.org.edu.ifrn.LojaCarro.dto.LogMensagemDTO;
import br.org.edu.ifrn.LojaCarro.model.Log;
import br.org.edu.ifrn.LojaCarro.repository.LogRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LogPersistenciaServiceTest {

    @Mock
    private LogRepository logRepository;

    @InjectMocks
    private LogPersistenciaService logPersistenciaService;

    @Test
    void deveGravarOsCamposRecebidos() {
        LocalDateTime horario = LocalDateTime.of(2026, 12, 3, 10, 30);
        when(logRepository.save(any(Log.class))).thenAnswer(inv -> {
            Log l = inv.getArgument(0);
            l.setId(1L);
            return l;
        });

        Log salvo = logPersistenciaService.salvar(new LogMensagemDTO(
                horario, 7L, 2L, "CRIAR_CARRO", "{\"modelo\":\"Onix\"}"));

        assertEquals(1L, salvo.getId());
        assertEquals(horario, salvo.getHorario());
        assertEquals(7L, salvo.getIdCarro());
        assertEquals(2L, salvo.getIdUsuario());
        assertEquals("CRIAR_CARRO", salvo.getOperacao());
        assertEquals("{\"modelo\":\"Onix\"}", salvo.getParametros());
    }

    @Test
    void deveUsarHorarioAtualQuandoNaoInformado() {
        when(logRepository.save(any(Log.class))).thenAnswer(inv -> inv.getArgument(0));

        LocalDateTime antes = LocalDateTime.now();
        Log salvo = logPersistenciaService.salvar(new LogMensagemDTO(
                null, null, 1L, "LOGIN", "{\"email\":\"a@b.com\"}"));
        LocalDateTime depois = LocalDateTime.now();

        assertNotNull(salvo.getHorario());
        assertFalse(salvo.getHorario().isBefore(antes));
        assertFalse(salvo.getHorario().isAfter(depois));
    }

    @Test
    void deveRecusarOperacaoVazia() {
        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> logPersistenciaService.salvar(new LogMensagemDTO(
                        LocalDateTime.now(), null, 1L, " ", null)));

        assertEquals(400, erro.getStatusCode().value());
        verifyNoInteractions(logRepository);
    }
}
