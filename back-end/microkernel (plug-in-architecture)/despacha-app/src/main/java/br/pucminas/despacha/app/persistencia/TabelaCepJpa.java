package br.pucminas.despacha.app.persistencia;

import br.pucminas.despacha.nucleo.cep.CidadeCep;
import br.pucminas.despacha.nucleo.cep.FaixaCep;
import br.pucminas.despacha.nucleo.cep.TabelaCep;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
class TabelaCepJpa implements TabelaCep {

    private final FaixaCepJpa faixas;

    TabelaCepJpa(FaixaCepJpa faixas) {
        this.faixas = faixas;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CidadeCep> buscar(String cep) {
        return faixas.contendo(cep).stream().findFirst().map(faixa -> faixa.cidade().paraDominio());
    }

    @Override
    @Transactional(readOnly = true)
    public List<FaixaCep> faixas() {
        return faixas.findAll().stream().map(FaixaCepEntity::paraDominio).toList();
    }
}
