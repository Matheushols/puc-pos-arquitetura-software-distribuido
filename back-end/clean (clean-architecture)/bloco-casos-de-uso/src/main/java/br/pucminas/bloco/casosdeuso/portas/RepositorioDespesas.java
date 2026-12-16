package br.pucminas.bloco.casosdeuso.portas;

import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.Despesa;

import java.util.List;

public interface RepositorioDespesas {

    List<Despesa> daCompetencia(CondominioId condominio, Competencia competencia);

    void salvar(Despesa despesa);
}
