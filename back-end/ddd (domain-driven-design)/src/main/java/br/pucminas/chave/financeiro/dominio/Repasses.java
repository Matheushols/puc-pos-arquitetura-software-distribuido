package br.pucminas.chave.financeiro.dominio;

import br.pucminas.chave.comum.PessoaId;
import org.jmolecules.ddd.annotation.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface Repasses {

    Optional<Repasse> porId(RepasseId id);

    boolean existeParaCobranca(CobrancaId cobrancaId);

    List<Repasse> doProprietario(PessoaId proprietario);

    List<RepasseId> previstosAte(LocalDate data);

    void salvar(Repasse repasse);
}
