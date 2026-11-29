package br.org.edu.ifrn.LojaCarro.repository;

import br.org.edu.ifrn.LojaCarro.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByNome(String nome);
    boolean existsByNome(String nome);

    Optional<Usuario> findByEmail(String email);
    boolean existsByEmail(String email);

    boolean existsByNomeIgnoreCaseAndIdNot(String nome, Long id);
    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    List<Usuario> findByPerfilOrderByNomeAsc(String perfil);

}
