package br.pucminas.bloco.casosdeuso.portas;

import br.pucminas.bloco.entidades.Cobranca;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.ItemAdicional;
import br.pucminas.bloco.entidades.ReservaId;
import br.pucminas.bloco.entidades.UnidadeId;

import java.util.List;
import java.util.Optional;

public interface RepositorioCobrancas {

    /** Inserts a new charge, attaching its additional items, or updates the payment of an existing one. */
    void salvar(Cobranca cobranca);

    /** Locks the charge until the end of the unit of work, so a repeated webhook pays it only once (T10). */
    Optional<Cobranca> porNossoNumeroParaAtualizar(String nossoNumero);

    /** Most recent month first. */
    List<Cobranca> daUnidade(UnidadeId unidade);

    List<Cobranca> daCompetencia(CondominioId condominio, Competencia competencia);

    /** Charges of the condominium that are not paid yet, whether past due or not. */
    List<Cobranca> emAberto(CondominioId condominio);

    /** RN13: items waiting for the next charge of the unit. */
    List<ItemAdicional> itensPendentes(UnidadeId unidade);

    void adicionarItemPendente(UnidadeId unidade, ItemAdicional item);

    /** Removes the fee of a booking that is not billed yet; {@code false} when it was billed already. */
    boolean removerItemPendenteDaReserva(ReservaId reserva);
}
