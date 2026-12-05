package br.org.edu.ifrn.LojaCarro.controllers;

import br.org.edu.ifrn.LojaCarro.dto.LogMensagemDTO;
import br.org.edu.ifrn.LojaCarro.dto.LogResponse;
import br.org.edu.ifrn.LojaCarro.model.Log;
import br.org.edu.ifrn.LojaCarro.services.LogPersistenciaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Endpoint consumido pelo futuro consumidor do RabbitMQ.
 * Autenticacao: HTTP Basic (usuario/senha), sem JWT.
 */
@RestController
@RequestMapping("/log")
public class LogController {

    @Autowired
    private LogPersistenciaService logPersistenciaService;

    @PostMapping
    public ResponseEntity<LogResponse> gravar(@RequestBody LogMensagemDTO dto) {
        Log salvo = logPersistenciaService.salvar(dto);
        return ResponseEntity.status(HttpStatus.CREATED).body(logPersistenciaService.paraResponse(salvo));
    }

    /** Painel do front: exige JWT de ADMIN (ver SecurityConfig). */
    @GetMapping
    public ResponseEntity<List<LogResponse>> listar() {
        return ResponseEntity.ok(logPersistenciaService.listarResponses());
    }
}
