package br.org.edu.ifrn.LojaCarro.services;

import br.org.edu.ifrn.LojaCarro.dto.LogMensagemDTO;
import br.org.edu.ifrn.LojaCarro.dto.LogResponse;
import br.org.edu.ifrn.LojaCarro.model.Carro;
import br.org.edu.ifrn.LojaCarro.model.Log;
import br.org.edu.ifrn.LojaCarro.model.Usuario;
import br.org.edu.ifrn.LojaCarro.repository.CarroRepository;
import br.org.edu.ifrn.LojaCarro.repository.LogRepository;
import br.org.edu.ifrn.LojaCarro.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Persiste logs de auditoria no banco para exibição no painel do front.
 */
@Service
public class LogPersistenciaService {

    @Autowired
    private LogRepository logRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private CarroRepository carroRepository;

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

    /** Lista os logs mais recentes primeiro, para o painel do front. */
    public List<Log> listar() {
        return logRepository.findAll(Sort.by(Sort.Direction.DESC, "horario"));
    }

    public List<LogResponse> listarResponses() {
        List<Log> logs = listar();
        Map<Long, Usuario> usuarios = carregarUsuarios(logs);
        Map<Long, Carro> carros = carregarCarros(logs);
        return logs.stream()
                .map(log -> LogResponse.de(log, usuarios.get(log.getIdUsuario()), carros.get(log.getIdCarro())))
                .toList();
    }

    public LogResponse paraResponse(Log log) {
        Usuario usuario = log.getIdUsuario() != null ? usuarioRepository.findById(log.getIdUsuario()).orElse(null) : null;
        Carro carro = log.getIdCarro() != null ? carroRepository.findById(log.getIdCarro()).orElse(null) : null;
        return LogResponse.de(log, usuario, carro);
    }

    private Map<Long, Usuario> carregarUsuarios(List<Log> logs) {
        Set<Long> ids = logs.stream().map(Log::getIdUsuario).filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) return Map.of();
        return usuarioRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Usuario::getId, Function.identity(), (a, b) -> a));
    }

    private Map<Long, Carro> carregarCarros(List<Log> logs) {
        Set<Long> ids = logs.stream().map(Log::getIdCarro).filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) return Map.of();
        return carroRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Carro::getId, Function.identity(), (a, b) -> a));
    }
}
