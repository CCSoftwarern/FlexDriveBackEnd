package br.org.edu.ifrn.LojaCarro.services;

import br.org.edu.ifrn.LojaCarro.dto.LogMensagemDTO;
import br.org.edu.ifrn.LojaCarro.model.Log;
import br.org.edu.ifrn.LojaCarro.repository.LogRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;

/**
 * Grava no banco a mensagem recebida do RabbitMQ.
 * Quem chama e o consumidor futuro, via POST /log.
 */
@Service
public class LogPersistenciaService {

    @Autowired
    private LogRepository logRepository;

    public Log salvar(LogMensagemDTO dto) {
        if (dto == null || dto.operacao() == null || dto.operacao().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O campo operacao e obrigatorio.");
        }

        Log log = new Log();
        log.setHorario(dto.horario() != null ? dto.horario() : LocalDateTime.now());
        log.setIdCarro(dto.idCarro());
        log.setIdUsuario(dto.idUsuario());
        log.setOperacao(dto.operacao());
        log.setParametros(dto.parametros());

        return logRepository.save(log);
    }
}
