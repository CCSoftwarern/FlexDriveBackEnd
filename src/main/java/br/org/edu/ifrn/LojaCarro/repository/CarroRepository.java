package br.org.edu.ifrn.LojaCarro.repository;

import br.org.edu.ifrn.LojaCarro.model.Carro;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CarroRepository extends JpaRepository<Carro, Long> {

    Optional<Carro> findFirstByModelo(String modelo);

    List<Carro> findByMarcaIgnoreCase(String marca);

    List<Carro> findBySituacaoIgnoreCase(String situacao);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Carro c where c.id = :id")
    Optional<Carro> findByIdParaAgendar(@Param("id") Long id);
}
