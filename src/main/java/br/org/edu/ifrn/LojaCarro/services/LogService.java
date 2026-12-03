package br.org.edu.ifrn.LojaCarro.services;

import br.org.edu.ifrn.LojaCarro.dto.LogMensagemDTO;
import br.org.edu.ifrn.LojaCarro.model.Usuario;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;

/**
 * Monta a mensagem de log e publica no RabbitMQ.
 * Nao grava no banco: quem persiste e o outro backend (consumidor).
 */
@Service
public class LogService {

    private static final Logger log = LoggerFactory.getLogger(LogService.class);

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${app.log.rabbit.enabled:false}")
    private boolean habilitado;

    @Value("${app.log.exchange:logs.exchange}")
    private String exchange;

    @Value("${app.log.routing-key:logs}")
    private String routingKey;

    /** Usa o usuario autenticado no SecurityContext (principal do JwtAuthFilter). */
    public void registrar(String operacao, Long idCarro, Object parametros) {
        registrar(operacao, idCarro, usuarioAtualId(), parametros);
    }

    /** Use esta sobrecarga quando nao houver usuario no contexto (login/registro). */
    public void registrar(String operacao, Long idCarro, Long idUsuario, Object parametros) {
        LogMensagemDTO dto = new LogMensagemDTO(
                LocalDateTime.now(), idCarro, idUsuario, operacao, paraJson(parametros));

        if (!habilitado) {
            log.info("Log local (RabbitMQ desabilitado): {}", dto);
            return;
        }

        // Se houver transacao aberta, so publica depois do commit.
        // Assim nao registramos uma operacao que acabou em rollback.
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publicar(dto);
                }
            });
        } else {
            publicar(dto);
        }
    }

    private void publicar(LogMensagemDTO dto) {
        try {
            rabbitTemplate.convertAndSend(exchange, routingKey, dto);
        } catch (Exception e) {
            // Broker fora do ar nao pode derrubar a operacao do cliente.
            log.warn("Falha ao publicar log no RabbitMQ: {}", e.getMessage());
        }
    }

    private Long usuarioAtualId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();

        if (auth != null && auth.getPrincipal() instanceof Usuario usuario) {
            return usuario.getId();
        }
        return null;
    }

    private String paraJson(Object parametros) {
        if (parametros == null) {
            return null;
        }
        if (parametros instanceof String texto) {
            return texto;
        }
        try {
            return objectMapper.writeValueAsString(parametros);
        } catch (JsonProcessingException e) {
            return String.valueOf(parametros);
        }
    }
}
