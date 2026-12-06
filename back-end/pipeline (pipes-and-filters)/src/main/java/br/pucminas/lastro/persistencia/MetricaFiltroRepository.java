package br.pucminas.lastro.persistencia;

import br.pucminas.lastro.dominio.MetricaFiltro;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MetricaFiltroRepository extends JpaRepository<MetricaFiltro, Long> {

    List<MetricaFiltro> findByImportacaoIdOrderByOrdem(long importacaoId);
}
