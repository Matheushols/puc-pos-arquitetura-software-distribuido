package br.pucminas.pulso.acesso.persistencia;

import br.pucminas.pulso.acesso.dominio.Passagem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;

public interface PassagemRepository extends JpaRepository<Passagem, Long> {

    @Query("select max(p.ocorridaEm) from Passagem p where p.alunoId = :alunoId and p.decisao = 'LIBERADA'")
    Optional<Instant> ultimaLiberada(Long alunoId);
}
