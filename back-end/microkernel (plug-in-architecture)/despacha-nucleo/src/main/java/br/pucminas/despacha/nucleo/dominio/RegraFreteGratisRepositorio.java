package br.pucminas.despacha.nucleo.dominio;

import java.util.Optional;

public interface RegraFreteGratisRepositorio {

    RegraFreteGratis salvar(long lojaId, RegraFreteGratis regra);

    Optional<RegraFreteGratis> daLoja(long lojaId);
}
