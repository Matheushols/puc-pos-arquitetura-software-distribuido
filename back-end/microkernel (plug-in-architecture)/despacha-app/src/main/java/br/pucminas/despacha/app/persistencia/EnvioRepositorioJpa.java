package br.pucminas.despacha.app.persistencia;

import br.pucminas.despacha.nucleo.dominio.Envio;
import br.pucminas.despacha.nucleo.dominio.EnvioRepositorio;
import br.pucminas.despacha.nucleo.erros.CotacaoJaUtilizadaException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
class EnvioRepositorioJpa implements EnvioRepositorio {

    private final EnvioJpa envios;
    private final OpcaoFreteJpa opcoes;

    EnvioRepositorioJpa(EnvioJpa envios, OpcaoFreteJpa opcoes) {
        this.envios = envios;
        this.opcoes = opcoes;
    }

    @Override
    @Transactional
    public long proximoNumero() {
        return envios.proximoNumero();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existeParaCotacao(long cotacaoId) {
        return envios.existsByCotacaoId(cotacaoId);
    }

    /**
     * UNIQUE (cotacao_id) turns a concurrent second shipment into the core's RN17 error. Not transactional
     * on purpose: each repository call runs in its own transaction, so a refused insert does not poison an outer one.
     */
    @Override
    public Envio salvar(Envio envio) {
        Optional<EnvioEntity> existente = envios.findById(envio.id());
        if (existente.isPresent()) {
            existente.get().atualizar(envio);
            return envios.save(existente.get()).paraDominio();
        }
        try {
            OpcaoFreteEntity opcao = opcoes.findById(envio.opcao().id()).orElseThrow();
            return envios.saveAndFlush(EnvioEntity.de(envio, opcao)).paraDominio();
        } catch (DataIntegrityViolationException e) {
            throw new CotacaoJaUtilizadaException("A cotação %d já gerou um envio.".formatted(envio.cotacaoId()));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Envio> buscar(long id) {
        return envios.findById(id).map(EnvioEntity::paraDominio);
    }
}
