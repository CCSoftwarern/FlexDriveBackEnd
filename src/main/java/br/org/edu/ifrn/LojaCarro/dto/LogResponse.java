package br.org.edu.ifrn.LojaCarro.dto;

import br.org.edu.ifrn.LojaCarro.model.Carro;
import br.org.edu.ifrn.LojaCarro.model.Log;
import br.org.edu.ifrn.LojaCarro.model.Usuario;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;

public record LogResponse(
        @JsonProperty("id") Long id,
        @JsonProperty("horario") LocalDateTime horario,
        @JsonProperty("id_carro") Long idCarro,
        @JsonProperty("veiculo") String veiculo,
        @JsonProperty("id_usuario") Long idUsuario,
        @JsonProperty("usuario") String usuario,
        @JsonProperty("operacao") String operacao,
        @JsonProperty("parametros") String parametros
) {
    public static LogResponse de(Log log, Usuario usuario, Carro carro) {
        String nomeUsuario = usuario != null ? usuario.getNome() : null;
        String descricaoVeiculo = carro != null ? rotuloVeiculo(carro) : null;
        return new LogResponse(
                log.getId(),
                log.getHorario(),
                log.getIdCarro(),
                descricaoVeiculo,
                log.getIdUsuario(),
                nomeUsuario,
                log.getOperacao(),
                log.getParametros());
    }

    private static String rotuloVeiculo(Carro carro) {
        String marca = carro.getMarca() != null ? carro.getMarca().trim() : "";
        String modelo = carro.getModelo() != null ? carro.getModelo().trim() : "";
        String rotulo = (marca + " " + modelo).trim();
        return rotulo.isBlank() ? "Veículo #" + carro.getId() : rotulo;
    }
}
