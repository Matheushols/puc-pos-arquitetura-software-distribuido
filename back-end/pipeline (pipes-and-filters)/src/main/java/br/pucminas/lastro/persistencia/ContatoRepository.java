package br.pucminas.lastro.persistencia;

import br.pucminas.lastro.dominio.Contato;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContatoRepository extends JpaRepository<Contato, Long> {
}
