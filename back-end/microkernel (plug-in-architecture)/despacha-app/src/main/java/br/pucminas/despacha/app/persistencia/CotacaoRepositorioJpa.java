package br.pucminas.despacha.app.persistencia;

import br.pucminas.despacha.nucleo.cep.ResolvedorCep;
import br.pucminas.despacha.nucleo.dominio.Cotacao;
import br.pucminas.despacha.nucleo.dominio.CotacaoRepositorio;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
class CotacaoRepositorioJpa implements CotacaoRepositorio {

    private final CotacaoJpa cotacoes;
    private final ResolvedorCep resolvedor;

    CotacaoRepositorioJpa(CotacaoJpa cotacoes, @Lazy ResolvedorCep resolvedor) {
        this.cotacoes = cotacoes;
        this.resolvedor = resolvedor;
    }

    @Override
    @Transactional
    public Cotacao salvar(Cotacao cotacao) {
        return cotacoes.saveAndFlush(CotacaoEntity.de(cotacao)).paraDominio(resolvedor::resolver);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Cotacao> buscar(long id) {
        return cotacoes.findById(id).map(entidade -> entidade.paraDominio(resolvedor::resolver));
    }
}
