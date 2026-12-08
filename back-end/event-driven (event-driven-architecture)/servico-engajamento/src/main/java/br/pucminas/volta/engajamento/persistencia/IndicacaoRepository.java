package br.pucminas.volta.engajamento.persistencia;

import br.pucminas.volta.engajamento.dominio.Indicacao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface IndicacaoRepository extends JpaRepository<Indicacao, UUID> {
}
