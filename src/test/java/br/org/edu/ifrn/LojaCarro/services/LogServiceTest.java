package br.org.edu.ifrn.LojaCarro.services;

import br.org.edu.ifrn.LojaCarro.dto.LogMensagemDTO;
import br.org.edu.ifrn.LojaCarro.model.Usuario;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class LogServiceTest {

    private RabbitTemplate rabbitTemplate;
    private LogService logService;

    @BeforeEach
    void configurar() {
        rabbitTemplate = mock(RabbitTemplate.class);

        logService = new LogService();
        ReflectionTestUtils.setField(logService, "rabbitTemplate", rabbitTemplate);
        ReflectionTestUtils.setField(logService, "objectMapper",
                new ObjectMapper().registerModule(new JavaTimeModule()));
        ReflectionTestUtils.setField(logService, "habilitado", true);
        ReflectionTestUtils.setField(logService, "exchange", "logs.exchange");
        ReflectionTestUtils.setField(logService, "routingKey", "logs");
    }

    @AfterEach
    void limpar() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void devePublicarMensagemComOsCamposDoContrato() {
        Usuario usuario = new Usuario();
        usuario.setId(7L);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(usuario, null, List.of()));

        logService.registrar("CRIAR_CARRO", 10L, Map.of("modelo", "Onix", "preco", 74990.0));

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate).convertAndSend(eq("logs.exchange"), eq("logs"), captor.capture());

        LogMensagemDTO dto = (LogMensagemDTO) captor.getValue();
        assertEquals(7L, dto.idUsuario());
        assertEquals(10L, dto.idCarro());
        assertEquals("CRIAR_CARRO", dto.operacao());
        assertNotNull(dto.horario());
        assertTrue(dto.parametros().contains("\"modelo\":\"Onix\""));
    }

    @Test
    void deveUsarIdDoUsuarioInformadoNoLogin() {
        logService.registrar("LOGIN", null, 3L, Map.of("email", "admin@flexdrive.com"));

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate).convertAndSend(eq("logs.exchange"), eq("logs"), captor.capture());

        LogMensagemDTO dto = (LogMensagemDTO) captor.getValue();
        assertEquals(3L, dto.idUsuario());
        assertNull(dto.idCarro());
        assertEquals("LOGIN", dto.operacao());
        assertTrue(dto.parametros().contains("admin@flexdrive.com"));
    }

    @Test
    void naoDeveQuebrarQuandoRabbitEstiverFora() {
        doThrow(new AmqpException("broker offline"))
                .when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class));

        assertDoesNotThrow(() ->
                logService.registrar("LOGIN", null, 1L, Map.of("email", "a@b.com")));
    }

    @Test
    void naoDevePublicarQuandoDesabilitado() {
        ReflectionTestUtils.setField(logService, "habilitado", false);

        logService.registrar("LOGIN", null, 1L, Map.of("email", "a@b.com"));

        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    void mensagemJsonDeveTerOsCamposSnakeCase() {
        // simula o que o RabbitTemplate faz com o Jackson2JsonMessageConverter
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter(
                new ObjectMapper().registerModule(new JavaTimeModule()));

        LogMensagemDTO dto = new LogMensagemDTO(
                LocalDateTime.now(), 10L, 7L, "CRIAR_CARRO", "{\"modelo\":\"Onix\"}");

        Message mensagem = converter.toMessage(dto, new MessageProperties());
        String json = new String(mensagem.getBody(), StandardCharsets.UTF_8);

        assertTrue(json.contains("\"horario\""));
        assertTrue(json.contains("\"id_carro\":10"));
        assertTrue(json.contains("\"id_usuario\":7"));
        assertTrue(json.contains("\"operacao\":\"CRIAR_CARRO\""));
        assertTrue(json.contains("\"parametros\""));
    }
}
