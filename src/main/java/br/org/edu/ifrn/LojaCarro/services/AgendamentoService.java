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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.text.Normalizer;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class AgendamentoService {

    public static final int DURACAO_MINUTOS = 30;

    private static final LocalTime ABERTURA = LocalTime.of(8, 0);
    private static final LocalTime FECHAMENTO = LocalTime.of(18, 0);
    private static final Set<DayOfWeek> DIAS_FUNCIONAMENTO =
            EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.SATURDAY);

    private static final Set<String> STATUS_VALIDOS =
            Set.of("PENDENTE", "CONFIRMADO", "CONCLUIDO", "CANCELADO");

    private static final Set<String> STATUS_FINAIS = Set.of("CONCLUIDO", "CANCELADO");

    private static final Set<String> STATUS_ATIVOS = Set.of("PENDENTE", "CONFIRMADO");

    public record HorarioDisponivel(LocalDateTime dataHora, boolean disponivel) {}

    public record DisponibilidadeResponse(Long idCarro, LocalDate data, List<HorarioDisponivel> horarios) {}

    @Autowired
    private AgendamentoRepository agendamentoRepository;

    @Autowired
    private CarroRepository carroRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private LogService logService;

    @Transactional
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

        Usuario dono = resolverDono(solicitante, idCliente);

        Carro carro = carroRepository.findByIdParaAgendar(idCarro)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Veículo não encontrado."));

        validarVeiculoDisponivel(carro);
        validarHorario(dataHora);
        validarConflito(carro, dataHora);

        Agendamento agendamento = new Agendamento();
        agendamento.setUsuario(dono);
        agendamento.setCarro(carro);
        agendamento.setDataHora(dataHora);
        agendamento.setObservacao(normalizarObservacao(observacao));
        agendamento.setStatus("PENDENTE");

        Agendamento salvo = agendamentoRepository.save(agendamento);

        Map<String, Object> parametros = new HashMap<>();
        parametros.put("idAgendamento", salvo.getId());
        parametros.put("dataHora", salvo.getDataHora());
        parametros.put("idCliente", dono.getId());
        logService.registrar("CRIAR_AGENDAMENTO", salvo.getCarro().getId(), solicitante.getId(), parametros);

        return salvo;
    }

    public DisponibilidadeResponse disponibilidade(Long idCarro, LocalDate data) {
        if (idCarro == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Escolha o veículo.");
        }
        if (data == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Escolha a data.");
        }
        if (data.isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Não é possível consultar datas passadas.");
        }

        Carro carro = carroRepository.findById(idCarro)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Veículo não encontrado."));

        validarVeiculoDisponivel(carro);

        if (!DIAS_FUNCIONAMENTO.contains(data.getDayOfWeek())) {
            return new DisponibilidadeResponse(carro.getId(), data, List.of());
        }

        List<Agendamento> doDia = agendamentoRepository.findByCarro_IdAndStatusInAndDataHoraBetween(
                carro.getId(), STATUS_ATIVOS, data.atStartOfDay(), data.plusDays(1).atStartOfDay());

        List<HorarioDisponivel> horarios = new ArrayList<>();
        LocalDateTime agora = LocalDateTime.now();

        LocalTime hora = ABERTURA;
        while (!hora.plusMinutes(DURACAO_MINUTOS).isAfter(FECHAMENTO)) {
            LocalDateTime inicioSlot = LocalDateTime.of(data, hora);
            LocalDateTime fimSlot = inicioSlot.plusMinutes(DURACAO_MINUTOS);

            boolean ocupado = doDia.stream().anyMatch(a -> {
                LocalDateTime inicioExistente = a.getDataHora();
                LocalDateTime fimExistente = inicioExistente.plusMinutes(DURACAO_MINUTOS);
                return inicioExistente.isBefore(fimSlot) && fimExistente.isAfter(inicioSlot);
            });

            boolean futuro = inicioSlot.isAfter(agora);
            horarios.add(new HorarioDisponivel(inicioSlot, futuro && !ocupado));

            hora = hora.plusMinutes(DURACAO_MINUTOS);
        }

        return new DisponibilidadeResponse(carro.getId(), data, horarios);
    }

    public List<Agendamento> listarDoUsuario(Long idUsuario) {
        return agendamentoRepository.findByUsuarioIdOrderByDataHoraDesc(idUsuario);
    }

    public List<Agendamento> listarTodos() {
        return agendamentoRepository.findAllByOrderByDataHoraDesc();
    }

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

        Agendamento salvo = agendamentoRepository.save(agendamento);
        logService.registrar("ALTERAR_STATUS_AGENDAMENTO", salvo.getCarro().getId(), solicitante.getId(),
                Map.of("idAgendamento", salvo.getId(), "status", salvo.getStatus()));

        return salvo;
    }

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
        if (!admin && !agendamento.getDataHora().isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Só é possível cancelar agendamentos futuros.");
        }
        if (STATUS_FINAIS.contains(agendamento.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Este agendamento já foi " + agendamento.getStatus().toLowerCase() + ".");
        }

        agendamento.setStatus("CANCELADO");

        Agendamento salvo = agendamentoRepository.save(agendamento);
        logService.registrar("CANCELAR_AGENDAMENTO", salvo.getCarro().getId(), solicitante.getId(),
                Map.of("idAgendamento", salvo.getId()));

        return salvo;
    }

    private void validarVeiculoDisponivel(Carro carro) {
        if (!"DISPONIVEL".equals(semAcento(carro.getSituacao()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Este veículo não está disponível para test drive.");
        }
    }

    private void validarHorario(LocalDateTime dataHora) {
        if (!dataHora.isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Não é possível agendar em datas passadas.");
        }
        if (!DIAS_FUNCIONAMENTO.contains(dataHora.getDayOfWeek())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A loja não funciona nesse dia da semana.");
        }

        LocalTime inicio = dataHora.toLocalTime();
        LocalTime fim = inicio.plusMinutes(DURACAO_MINUTOS);

        if (inicio.isBefore(ABERTURA) || fim.isAfter(FECHAMENTO)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Horário fora do funcionamento da loja (" + ABERTURA + " às " + FECHAMENTO + ").");
        }
    }

    private void validarConflito(Carro carro, LocalDateTime dataHora) {
        boolean conflito = agendamentoRepository
                .existsByCarro_IdAndStatusInAndDataHoraGreaterThanAndDataHoraLessThan(
                        carro.getId(),
                        STATUS_ATIVOS,
                        dataHora.minusMinutes(DURACAO_MINUTOS),
                        dataHora.plusMinutes(DURACAO_MINUTOS));

        if (conflito) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Este veículo já possui um test drive nesse horário.");
        }
    }

    private Usuario resolverDono(Usuario solicitante, Long idCliente) {
        if (idCliente == null || idCliente.equals(solicitante.getId())) {
            return solicitante;
        }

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

    private String semAcento(String valor) {
        if (valor == null) {
            return "";
        }
        return Normalizer.normalize(valor, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .trim()
                .toUpperCase();
    }
}
