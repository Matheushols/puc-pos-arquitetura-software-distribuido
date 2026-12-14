package br.pucminas.chave.financeiro.dominio;

import br.pucminas.chave.comum.Competencia;
import br.pucminas.chave.comum.ContratoId;
import org.jmolecules.ddd.annotation.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface Cobrancas {

    Optional<Cobranca> porId(CobrancaId id);

    List<Cobranca> doContrato(ContratoId contratoId);

    List<Cobranca> emAbertoDoContrato(ContratoId contratoId);

    boolean existeAluguel(ContratoId contratoId, Competencia competencia);

    List<CobrancaId> abertasComVencimentoAntesDe(LocalDate data);

    void salvar(Cobranca cobranca);
}
