package br.org.edu.ifrn.LojaCarro.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;

public record LogMensagemDTO(
        @JsonProperty("horario") LocalDateTime horario,
        @JsonProperty("id_carro") Long idCarro,
        @JsonProperty("id_usuario") Long idUsuario,
        @JsonProperty("operacao") String operacao,
        @JsonProperty("parametros") String parametros
) {}
