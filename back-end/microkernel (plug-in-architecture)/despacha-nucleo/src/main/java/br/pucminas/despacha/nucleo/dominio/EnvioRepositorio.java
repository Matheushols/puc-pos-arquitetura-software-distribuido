package br.pucminas.despacha.nucleo.dominio;

import java.util.Optional;

public interface EnvioRepositorio {

    /** Reserves the number of the next shipment, before the carrier is called. */
    long proximoNumero();

    boolean existeParaCotacao(long cotacaoId);

    /** Throws {@code CotacaoJaUtilizadaException} when another shipment already used the quote (RN17). */
    Envio salvar(Envio envio);

    Optional<Envio> buscar(long id);
}
