package br.org.edu.ifrn.LojaCarro.repository;

import br.org.edu.ifrn.LojaCarro.model.Agendamento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface AgendamentoRepository extends JpaRepository<Agendamento, Long> {

    List<Agendamento> findByUsuarioIdOrderByDataHoraDesc(Long idUsuario);

    List<Agendamento> findAllByOrderByDataHoraDesc();

    List<Agendamento> findByCarro_IdAndStatusInAndDataHoraBetween(
            Long idCarro, Collection<String> status, LocalDateTime inicio, LocalDateTime fim);

    boolean existsByCarro_IdAndStatusInAndDataHoraGreaterThanAndDataHoraLessThan(
            Long idCarro, Collection<String> status, LocalDateTime depoisDe, LocalDateTime antesDe);
}
