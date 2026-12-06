package br.pucminas.despacha.app.persistencia;

import br.pucminas.despacha.nucleo.dominio.RegraFreteGratis;
import br.pucminas.despacha.nucleo.dominio.RegraFreteGratisRepositorio;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/** One rule per store: setting it again replaces the previous one. */
@Repository
class RegraFreteGratisRepositorioJpa implements RegraFreteGratisRepositorio {

    private final RegraFreteGratisJpa regras;

    RegraFreteGratisRepositorioJpa(RegraFreteGratisJpa regras) {
        this.regras = regras;
    }

    @Override
    @Transactional
    public RegraFreteGratis salvar(long lojaId, RegraFreteGratis regra) {
        RegraFreteGratisEntity entidade = regras.findByLojaId(lojaId).orElseGet(() -> new RegraFreteGratisEntity(lojaId));
        entidade.atualizar(regra);
        return regras.save(entidade).paraDominio();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RegraFreteGratis> daLoja(long lojaId) {
        return regras.findByLojaId(lojaId).map(RegraFreteGratisEntity::paraDominio);
    }
}
