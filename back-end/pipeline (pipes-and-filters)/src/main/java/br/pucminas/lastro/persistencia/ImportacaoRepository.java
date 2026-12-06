package br.pucminas.lastro.persistencia;

import br.pucminas.lastro.dominio.Importacao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ImportacaoRepository extends JpaRepository<Importacao, Long> {

    Optional<Importacao> findByContaIdAndSha256(long contaId, String sha256);
}
