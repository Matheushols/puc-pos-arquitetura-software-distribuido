package br.pucminas.pulso.financeiro.persistencia;

import br.pucminas.pulso.financeiro.dominio.BloqueioFinanceiro;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BloqueioRepository extends JpaRepository<BloqueioFinanceiro, Long> {

    Optional<BloqueioFinanceiro> findByAlunoIdAndFimIsNull(Long alunoId);
}
