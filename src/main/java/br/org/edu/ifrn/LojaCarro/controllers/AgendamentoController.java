package br.org.edu.ifrn.LojaCarro.controllers;

import br.org.edu.ifrn.LojaCarro.model.Agendamento;
import br.org.edu.ifrn.LojaCarro.model.Usuario;
import br.org.edu.ifrn.LojaCarro.services.AgendamentoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/agendamento")
public class AgendamentoController {

    @Autowired
    private AgendamentoService agendamentoService;

    public record NovoAgendamento(Long idCliente, Long idCarro, LocalDateTime dataHora, String observacao) {}

    public record StatusRequest(String status) {}

    public record AgendamentoResponse(
            Long id,
            Long idCarro,
            String veiculo,
            String fotografia,
            String cliente,
            LocalDateTime dataHora,
            String observacao,
            String status,
            LocalDateTime criadoEm) {}

    /** CLIENTE agenda para si; ADMIN pode escolher o cliente (idCliente). */
    @PostMapping
    public ResponseEntity<AgendamentoResponse> criar(@RequestBody NovoAgendamento req) {
        Agendamento agendamento = agendamentoService.criar(
                usuarioAtual(), req.idCliente(), req.idCarro(), req.dataHora(), req.observacao());

        return ResponseEntity.status(HttpStatus.CREATED).body(paraResposta(agendamento));
    }

    @GetMapping("/disponibilidade")
    public ResponseEntity<AgendamentoService.DisponibilidadeResponse> disponibilidade(
            @RequestParam("carro") Long idCarro,
            @RequestParam("data") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {

        return ResponseEntity.ok(agendamentoService.disponibilidade(idCarro, data));
    }

    /** Agendamentos do usuário logado. */
    @GetMapping("/meus")
    public ResponseEntity<List<AgendamentoResponse>> meus() {
        List<AgendamentoResponse> lista = agendamentoService.listarDoUsuario(usuarioAtual().getId())
                .stream().map(this::paraResposta).toList();

        return ResponseEntity.ok(lista);
    }

    /** ADMIN: todos os agendamentos. */
    @GetMapping
    public ResponseEntity<List<AgendamentoResponse>> todos() {
        List<AgendamentoResponse> lista = agendamentoService.listarTodos()
                .stream().map(this::paraResposta).toList();

        return ResponseEntity.ok(lista);
    }

    /** ADMIN: confirma, conclui ou cancela um agendamento. */
    @PatchMapping("/{id}/status")
    public ResponseEntity<AgendamentoResponse> alterarStatus(
            @PathVariable Long id, @RequestBody StatusRequest req) {

        Agendamento agendamento = agendamentoService.alterarStatus(id, req.status(), usuarioAtual());
        return ResponseEntity.ok(paraResposta(agendamento));
    }

    /** CLIENTE cancela o próprio agendamento (ADMIN também pode). */
    @PatchMapping("/{id}/cancelar")
    public ResponseEntity<AgendamentoResponse> cancelar(@PathVariable Long id) {
        Agendamento agendamento = agendamentoService.cancelar(id, usuarioAtual());
        return ResponseEntity.ok(paraResposta(agendamento));
    }

    private Usuario usuarioAtual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();

        if (auth == null || !(auth.getPrincipal() instanceof Usuario usuario)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Faça login para continuar.");
        }
        return usuario;
    }

    private AgendamentoResponse paraResposta(Agendamento a) {
        String veiculo = a.getCarro() == null
                ? null
                : (a.getCarro().getMarca() + " " + a.getCarro().getModelo()).trim();

        return new AgendamentoResponse(
                a.getId(),
                a.getCarro() == null ? null : a.getCarro().getId(),
                veiculo,
                a.getCarro() == null ? null : a.getCarro().getFotografiaPrincipal(),
                a.getUsuario() == null ? null : a.getUsuario().getNome(),
                a.getDataHora(),
                a.getObservacao(),
                a.getStatus(),
                a.getCriadoEm());
    }
}
