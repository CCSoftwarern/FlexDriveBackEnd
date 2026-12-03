package br.org.edu.ifrn.LojaCarro.dto;

import br.org.edu.ifrn.LojaCarro.model.Log;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;

public record LogResponse(
        @JsonProperty("id") Long id,
        @JsonProperty("horario") LocalDateTime horario,
        @JsonProperty("id_carro") Long idCarro,
        @JsonProperty("id_usuario") Long idUsuario,
        @JsonProperty("operacao") String operacao,
        @JsonProperty("parametros") String parametros
) {
    public static LogResponse de(Log log) {
        return new LogResponse(
                log.getId(),
                log.getHorario(),
                log.getIdCarro(),
                log.getIdUsuario(),
                log.getOperacao(),
                log.getParametros());
    }
}
