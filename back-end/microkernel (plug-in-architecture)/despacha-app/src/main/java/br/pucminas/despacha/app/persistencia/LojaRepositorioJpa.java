package br.pucminas.despacha.app.persistencia;

import br.pucminas.despacha.nucleo.dominio.Loja;
import br.pucminas.despacha.nucleo.dominio.LojaRepositorio;
import br.pucminas.despacha.nucleo.erros.LojaJaCadastradaException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
class LojaRepositorioJpa implements LojaRepositorio {

    private final LojaJpa lojas;

    LojaRepositorioJpa(LojaJpa lojas) {
        this.lojas = lojas;
    }

    /** The unique CNPJ constraint settles a race the core's check cannot see; no outer transaction to poison. */
    @Override
    public Loja salvar(Loja loja) {
        try {
            return lojas.saveAndFlush(LojaEntity.de(loja)).paraDominio();
        } catch (DataIntegrityViolationException e) {
            throw new LojaJaCadastradaException("Já existe uma loja com o CNPJ %s.".formatted(loja.cnpj()));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Loja> buscar(long id) {
        return lojas.findById(id).map(LojaEntity::paraDominio);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existeCnpj(String cnpj) {
        return lojas.existsByCnpj(cnpj);
    }
}
