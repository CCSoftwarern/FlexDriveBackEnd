package br.org.edu.ifrn.LojaCarro.services;

import br.org.edu.ifrn.LojaCarro.model.Agendamento;
import br.org.edu.ifrn.LojaCarro.model.Carro;
import br.org.edu.ifrn.LojaCarro.model.Usuario;
import br.org.edu.ifrn.LojaCarro.repository.AgendamentoRepository;
import br.org.edu.ifrn.LojaCarro.repository.CarroRepository;
import br.org.edu.ifrn.LojaCarro.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
public class AgendamentoService {

    private static final Set<String> STATUS_VALIDOS =
            Set.of("PENDENTE", "CONFIRMADO", "CONCLUIDO", "CANCELADO");

    private static final Set<String> STATUS_FINAIS = Set.of("CONCLUIDO", "CANCELADO");

    @Autowired
    private AgendamentoRepository agendamentoRepository;

    @Autowired
    private CarroRepository carroRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    /**
     * CLIENTE agenda sempre para si (qualquer idCliente diferente do próprio é recusado).
     * ADMIN pode escolher o cliente; sem idCliente, agenda para si mesmo.
     */
    public Agendamento criar(Usuario solicitante, Long idCliente, Long idCarro,
                             LocalDateTime dataHora, String observacao) {
        if (solicitante == null || solicitante.getId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Faça login para agendar um test drive.");
        }
        if (idCarro == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Escolha o veículo do test drive.");
        }
        if (dataHora == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Escolha a data e o horário.");
        }
        if (dataHora.isBefore(LocalDateTime.now().plusMinutes(30))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Escolha uma data e um horário com pelo menos 30 minutos de antecedência.");
        }

        Usuario dono = resolverDono(solicitante, idCliente);

        Carro carro = carroRepository.findById(idCarro)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Veículo não encontrado."));

        if (!"DISPONIVEL".equalsIgnoreCase(carro.getSituacao())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Este veículo não está disponível para test drive.");
        }

        Agendamento agendamento = new Agendamento();
        agendamento.setUsuario(dono);
        agendamento.setCarro(carro);
        agendamento.setDataHora(dataHora);
        agendamento.setObservacao(normalizarObservacao(observacao));
        agendamento.setStatus("PENDENTE");

        return agendamentoRepository.save(agendamento);
    }

    public List<Agendamento> listarDoUsuario(Long idUsuario) {
        return agendamentoRepository.findByUsuarioIdOrderByDataHoraDesc(idUsuario);
    }

    public List<Agendamento> listarTodos() {
        return agendamentoRepository.findAllByOrderByDataHoraDesc();
    }

    /** ADMIN gerencia todos os agendamentos (confirmar, concluir, cancelar). */
    public Agendamento alterarStatus(Long id, String novoStatus, Usuario solicitante) {
        exigirAdmin(solicitante);

        Agendamento agendamento = buscar(id);

        String status = novoStatus == null ? "" : novoStatus.trim().toUpperCase();

        if (!STATUS_VALIDOS.contains(status)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Situação inválida. Use PENDENTE, CONFIRMADO, CONCLUIDO ou CANCELADO.");
        }
        if (STATUS_FINAIS.contains(agendamento.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Este agendamento já foi " + agendamento.getStatus().toLowerCase() + ".");
        }

        agendamento.setStatus(status);
        return agendamentoRepository.save(agendamento);
    }

    /**
     * CLIENTE cancela apenas os próprios agendamentos; ADMIN cancela qualquer um.
     */
    public Agendamento cancelar(Long id, Usuario solicitante) {
        if (solicitante == null || solicitante.getId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Faça login para continuar.");
        }

        Agendamento agendamento = buscar(id);

        boolean dono = agendamento.getUsuario() != null
                && agendamento.getUsuario().getId().equals(solicitante.getId());
        boolean admin = "ADMIN".equalsIgnoreCase(solicitante.getPerfil());

        if (!dono && !admin) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Você só pode cancelar os seus próprios agendamentos.");
        }
        if (STATUS_FINAIS.contains(agendamento.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Este agendamento já foi " + agendamento.getStatus().toLowerCase() + ".");
        }

        agendamento.setStatus("CANCELADO");
        return agendamentoRepository.save(agendamento);
    }

    private Usuario resolverDono(Usuario solicitante, Long idCliente) {
        // sem cliente escolhido (ou escolhendo a si mesmo): o dono é o próprio solicitante
        if (idCliente == null || idCliente.equals(solicitante.getId())) {
            return solicitante;
        }

        // escolher outra pessoa é privilégio do ADMIN
        exigirAdmin(solicitante);

        Usuario dono = usuarioRepository.findById(idCliente)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cliente não encontrado."));

        if (!"CLIENTE".equalsIgnoreCase(dono.getPerfil())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Só é possível agendar um test drive para um usuário com perfil CLIENTE.");
        }
        return dono;
    }

    private void exigirAdmin(Usuario usuario) {
        if (usuario == null || usuario.getId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Faça login para continuar.");
        }
        if (!"ADMIN".equalsIgnoreCase(usuario.getPerfil())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Apenas o administrador pode gerenciar os agendamentos.");
        }
    }

    private Agendamento buscar(Long id) {
        return agendamentoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Agendamento não encontrado."));
    }

    private String normalizarObservacao(String observacao) {
        if (observacao == null) {
            return null;
        }
        String texto = observacao.trim();
        if (texto.isEmpty()) {
            return null;
        }
        if (texto.length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A observação deve ter no máximo 500 caracteres.");
        }
        return texto;
    }
}
