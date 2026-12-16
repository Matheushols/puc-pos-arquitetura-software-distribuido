package br.pucminas.bloco.casosdeuso.cadastro;

import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.casosdeuso.portas.RepositorioCondominios;
import br.pucminas.bloco.entidades.CondominioId;

import java.util.List;

/** The condominiums someone manages. The scheduler uses it to close every month (section 8.4). */
public final class ListarCondominios {

    private final RepositorioCondominios condominios;

    public ListarCondominios(RepositorioCondominios condominios) {
        this.condominios = condominios;
    }

    public List<CondominioId> executar(Solicitante solicitante) {
        return condominios.todos().stream().filter(solicitante::gere).toList();
    }
}
