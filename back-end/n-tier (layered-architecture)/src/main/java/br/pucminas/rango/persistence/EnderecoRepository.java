package br.pucminas.rango.persistence;

import br.pucminas.rango.model.Endereco;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EnderecoRepository extends JpaRepository<Endereco, Long> {

    List<Endereco> findByClienteIdOrderById(Long clienteId);

    Optional<Endereco> findByIdAndClienteId(Long id, Long clienteId);
}
