package br.pucminas.navalha.modelo.repositorios;

import br.pucminas.navalha.modelo.entidades.PagamentoSinal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PagamentoSinalRepository extends JpaRepository<PagamentoSinal, Long> {

    Optional<PagamentoSinal> findByIdPix(String idPix);

    Optional<PagamentoSinal> findByAgendamentoId(Long agendamentoId);
}
