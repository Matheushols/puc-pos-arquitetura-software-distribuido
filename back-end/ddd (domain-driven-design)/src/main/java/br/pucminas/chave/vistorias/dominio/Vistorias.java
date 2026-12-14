package br.pucminas.chave.vistorias.dominio;

import br.pucminas.chave.comum.ContratoId;
import org.jmolecules.ddd.annotation.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface Vistorias {

    Optional<Vistoria> porId(VistoriaId id);

    Optional<Vistoria> doContrato(ContratoId contratoId, TipoVistoria tipo);

    List<Vistoria> doContrato(ContratoId contratoId);

    void salvar(Vistoria vistoria);
}
