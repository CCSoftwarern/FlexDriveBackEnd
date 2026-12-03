package br.org.edu.ifrn.LojaCarro.services;

import br.org.edu.ifrn.LojaCarro.model.Agendamento;
import br.org.edu.ifrn.LojaCarro.model.Carro;
import br.org.edu.ifrn.LojaCarro.model.Usuario;
import br.org.edu.ifrn.LojaCarro.repository.AgendamentoRepository;
import br.org.edu.ifrn.LojaCarro.repository.CarroRepository;
import br.org.edu.ifrn.LojaCarro.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AgendamentoServiceTest {

    // mocks dos repositórios que o service usa
    @Mock
    private AgendamentoRepository agendamentoRepository;

    @Mock
    private CarroRepository carroRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private LogService logService;

    // o service de verdade, com os mocks injetados
    @InjectMocks
    private AgendamentoService agendamentoService;

    // uso sempre a próxima segunda pra data ser futura e a loja estar aberta
    private LocalDate proximaSegunda() {
        return LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    }

    // carro só com os dados que o teste precisa
    private Carro carro(Long id, String situacao) {
        Carro carro = new Carro();
        carro.setId(id);
        carro.setModelo("Corolla");
        carro.setSituacao(situacao);
        return carro;
    }

    // usuário só com id, nome e perfil
    private Usuario usuario(Long id, String nome, String perfil) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setNome(nome);
        usuario.setPerfil(perfil);
        return usuario;
    }

    // agendamento pronto pra usar nos cenários
    private Agendamento agendamento(Carro carro, Usuario usuario,
                                    LocalDateTime dataHora, String status) {
        Agendamento agendamento = new Agendamento();
        agendamento.setId(5L);
        agendamento.setCarro(carro);
        agendamento.setUsuario(usuario);
        agendamento.setDataHora(dataHora);
        agendamento.setStatus(status);
        return agendamento;
    }

    @Test
    void deveMostrarHorarioOcupadoComoIndisponivel() {
        Carro corolla = carro(1L, "DISPONIVEL");
        LocalDate data = proximaSegunda();
        LocalDateTime ocupado = LocalDateTime.of(data, LocalTime.of(14, 0));

        // já existe um agendamento confirmado às 14h
        when(carroRepository.findById(1L)).thenReturn(Optional.of(corolla));
        when(agendamentoRepository.findByCarro_IdAndStatusInAndDataHoraBetween(
                eq(1L), anyCollection(), eq(data.atStartOfDay()), eq(data.plusDays(1).atStartOfDay())))
                .thenReturn(List.of(agendamento(corolla, usuario(1L, "joao", "CLIENTE"),
                        ocupado, "CONFIRMADO")));

        AgendamentoService.DisponibilidadeResponse resposta =
                agendamentoService.disponibilidade(1L, data);

        // das 8h às 17h30 dá 20 horários de 30 minutos
        assertEquals(1L, resposta.idCarro());
        assertEquals(20, resposta.horarios().size());

        // 14h tem que estar indisponível e 15h livre
        assertFalse(resposta.horarios().stream()
                .filter(h -> h.dataHora().equals(ocupado))
                .findFirst().orElseThrow().disponivel());
        assertTrue(resposta.horarios().stream()
                .filter(h -> h.dataHora().equals(LocalDateTime.of(data, LocalTime.of(15, 0))))
                .findFirst().orElseThrow().disponivel());
    }

    @Test
    void deveRejeitarAgendamentoEmHorarioOcupado() {
        Carro corolla = carro(1L, "DISPONIVEL");
        Usuario cliente = usuario(1L, "joao", "CLIENTE");
        LocalDateTime dataHora = LocalDateTime.of(proximaSegunda(), LocalTime.of(14, 0));

        // finjo que já tem outro agendamento nesse horário
        when(carroRepository.findByIdParaAgendar(1L)).thenReturn(Optional.of(corolla));
        when(agendamentoRepository.existsByCarro_IdAndStatusInAndDataHoraGreaterThanAndDataHoraLessThan(
                eq(1L), anyCollection(), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(true);

        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> agendamentoService.criar(cliente, null, 1L, dataHora, null));

        // tem que dar 409 e não pode salvar
        assertEquals(HttpStatus.CONFLICT, erro.getStatusCode());
        assertTrue(erro.getReason().contains("já possui um test drive"));
        verify(agendamentoRepository, never()).save(any(Agendamento.class));
    }

    @Test
    void deveCriarAgendamentoComStatusPendente() {
        Carro corolla = carro(1L, "DISPONIVEL");
        Usuario cliente = usuario(1L, "joao", "CLIENTE");
        LocalDateTime dataHora = LocalDateTime.of(proximaSegunda(), LocalTime.of(14, 0));

        // aqui não tem conflito
        when(carroRepository.findByIdParaAgendar(1L)).thenReturn(Optional.of(corolla));
        when(agendamentoRepository.existsByCarro_IdAndStatusInAndDataHoraGreaterThanAndDataHoraLessThan(
                eq(1L), anyCollection(), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(false);
        when(agendamentoRepository.save(any(Agendamento.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        Agendamento criado = agendamentoService.criar(cliente, null, 1L, dataHora, "  quero ver o carro  ");

        // confiro o status, a data, a observação sem espaços e o cliente
        assertEquals("PENDENTE", criado.getStatus());
        assertEquals(dataHora, criado.getDataHora());
        assertEquals("quero ver o carro", criado.getObservacao());
        assertNotNull(criado.getCriadoEm());
        assertEquals(cliente, criado.getUsuario());
        verify(agendamentoRepository).save(any(Agendamento.class));
    }

    @Test
    void naoDeveConsiderarAgendamentoCanceladoNoConflito() {
        Carro corolla = carro(1L, "DISPONIVEL");
        Usuario cliente = usuario(1L, "joao", "CLIENTE");
        LocalDateTime dataHora = LocalDateTime.of(proximaSegunda(), LocalTime.of(14, 0));

        when(carroRepository.findByIdParaAgendar(1L)).thenReturn(Optional.of(corolla));
        when(agendamentoRepository.existsByCarro_IdAndStatusInAndDataHoraGreaterThanAndDataHoraLessThan(
                eq(1L), anyCollection(), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(false);
        when(agendamentoRepository.save(any(Agendamento.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        agendamentoService.criar(cliente, null, 1L, dataHora, null);

        // cancelado não pode entrar na conta, senão o horário nunca libera
        verify(agendamentoRepository).existsByCarro_IdAndStatusInAndDataHoraGreaterThanAndDataHoraLessThan(
                eq(1L),
                argThat(status -> status.contains("PENDENTE")
                        && status.contains("CONFIRMADO")
                        && !status.contains("CANCELADO")),
                any(LocalDateTime.class),
                any(LocalDateTime.class));
    }

    @Test
    void deveRejeitarVeiculoVendido() {
        Carro vendido = carro(1L, "VENDIDO");
        Usuario cliente = usuario(1L, "joao", "CLIENTE");
        LocalDateTime dataHora = LocalDateTime.of(proximaSegunda(), LocalTime.of(14, 0));

        when(carroRepository.findByIdParaAgendar(1L)).thenReturn(Optional.of(vendido));

        // carro vendido não pode ter test drive
        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> agendamentoService.criar(cliente, null, 1L, dataHora, null));

        assertEquals(HttpStatus.BAD_REQUEST, erro.getStatusCode());
        assertTrue(erro.getReason().contains("não está disponível"));
        verify(agendamentoRepository, never()).save(any(Agendamento.class));
    }

    @Test
    void deveRejeitarHorarioForaDoFuncionamento() {
        Carro corolla = carro(1L, "DISPONIVEL");
        Usuario cliente = usuario(1L, "joao", "CLIENTE");
        LocalDateTime dataHora = LocalDateTime.of(proximaSegunda(), LocalTime.of(19, 0));

        when(carroRepository.findByIdParaAgendar(1L)).thenReturn(Optional.of(corolla));

        // 19h a loja já fechou
        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> agendamentoService.criar(cliente, null, 1L, dataHora, null));

        assertEquals(HttpStatus.BAD_REQUEST, erro.getStatusCode());
        assertTrue(erro.getReason().contains("funcionamento"));
        verify(agendamentoRepository, never()).save(any(Agendamento.class));
    }

    @Test
    void deveCancelarAgendamentoFuturoDoProprioCliente() {
        Carro corolla = carro(1L, "DISPONIVEL");
        Usuario cliente = usuario(1L, "joao", "CLIENTE");
        LocalDateTime futuro = LocalDateTime.of(proximaSegunda(), LocalTime.of(14, 0));
        Agendamento existente = agendamento(corolla, cliente, futuro, "PENDENTE");

        when(agendamentoRepository.findById(5L)).thenReturn(Optional.of(existente));
        when(agendamentoRepository.save(any(Agendamento.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        // o dono pode cancelar um agendamento futuro
        Agendamento cancelado = agendamentoService.cancelar(5L, cliente);

        assertEquals("CANCELADO", cancelado.getStatus());
        verify(agendamentoRepository).save(existente);
    }

    @Test
    void deveRejeitarCancelamentoDeAgendamentoPassado() {
        Carro corolla = carro(1L, "DISPONIVEL");
        Usuario cliente = usuario(1L, "joao", "CLIENTE");
        LocalDateTime passado = LocalDateTime.now().minusDays(1);
        Agendamento existente = agendamento(corolla, cliente, passado, "PENDENTE");

        when(agendamentoRepository.findById(5L)).thenReturn(Optional.of(existente));

        // cliente não pode cancelar o que já passou
        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> agendamentoService.cancelar(5L, cliente));

        assertEquals(HttpStatus.BAD_REQUEST, erro.getStatusCode());
        assertTrue(erro.getReason().contains("futuros"));
        verify(agendamentoRepository, never()).save(any(Agendamento.class));
    }

    @Test
    void deveNegarCancelamentoDeAgendamentoDeOutroCliente() {
        Carro corolla = carro(1L, "DISPONIVEL");
        Usuario dono = usuario(1L, "joao", "CLIENTE");
        Usuario outro = usuario(2L, "maria", "CLIENTE");
        LocalDateTime futuro = LocalDateTime.of(proximaSegunda(), LocalTime.of(14, 0));
        Agendamento existente = agendamento(corolla, dono, futuro, "PENDENTE");

        when(agendamentoRepository.findById(5L)).thenReturn(Optional.of(existente));

        // maria não pode cancelar o agendamento do joão
        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> agendamentoService.cancelar(5L, outro));

        assertEquals(HttpStatus.FORBIDDEN, erro.getStatusCode());
        assertTrue(erro.getReason().contains("próprios agendamentos"));
        verify(agendamentoRepository, never()).save(any(Agendamento.class));
    }

    @Test
    void deveNegarAlteracaoDeStatusACliente() {
        Usuario cliente = usuario(1L, "joao", "CLIENTE");

        // só o admin pode mudar o status
        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> agendamentoService.alterarStatus(5L, "CONFIRMADO", cliente));

        assertEquals(HttpStatus.FORBIDDEN, erro.getStatusCode());
        assertTrue(erro.getReason().contains("administrador"));
        verify(agendamentoRepository, never()).findById(anyLong());
    }

    @Test
    void devePermitirQueAdminAltereStatus() {
        Usuario admin = usuario(9L, "admin", "ADMIN");
        Carro corolla = carro(1L, "DISPONIVEL");
        Agendamento existente = agendamento(corolla, usuario(1L, "joao", "CLIENTE"),
                LocalDateTime.of(proximaSegunda(), LocalTime.of(14, 0)), "PENDENTE");

        when(agendamentoRepository.findById(5L)).thenReturn(Optional.of(existente));
        when(agendamentoRepository.save(any(Agendamento.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        // admin confirma o agendamento
        Agendamento alterado = agendamentoService.alterarStatus(5L, "confirmado", admin);

        assertEquals("CONFIRMADO", alterado.getStatus());
        verify(agendamentoRepository).save(existente);
    }
}
