package br.pucminas.aval.orquestrador.atividades;

import br.pucminas.aval.api.pagamentos.Deposito;
import br.pucminas.aval.api.pagamentos.NovaReserva;
import br.pucminas.aval.api.pagamentos.ReservaCriada;
import br.pucminas.aval.api.pagamentos.ResultadoPix;
import io.temporal.activity.ActivityInterface;

import java.util.UUID;

@ActivityInterface
public interface PagamentosAtividades {

    ReservaCriada reservarCaixa(NovaReserva reserva);

    /** Compensation of {@link #reservarCaixa}, keyed by the request so it commutes with it (section 10.4). */
    void liberarCaixa(UUID pedidoId);

    /** @param tentativaDeChave 1 for the key of the request, 2 for the first new key, and so on */
    ResultadoPix depositarPix(Deposito deposito, int tentativaDeChave);
}
