package br.pucminas.pulso.financeiro.persistencia;

import br.pucminas.pulso.financeiro.dominio.Pagamento;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PagamentoRepository extends JpaRepository<Pagamento, Long> {

    Optional<Pagamento> findByIdExterno(String idExterno);

    Optional<Pagamento> findByMensalidadeId(Long mensalidadeId);
}
