package br.pucminas.lastro.persistencia;

import br.pucminas.lastro.dominio.ContaBancaria;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContaBancariaRepository extends JpaRepository<ContaBancaria, Long> {
}
