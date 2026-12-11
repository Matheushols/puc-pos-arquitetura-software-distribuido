package br.pucminas.aval.pagamentos.aplicacao;

import br.pucminas.aval.api.pagamentos.Deposito;
import br.pucminas.aval.api.pagamentos.ResultadoPix;
import br.pucminas.aval.api.pagamentos.StatusPix;
import br.pucminas.aval.comum.erros.ConflitoException;
import br.pucminas.aval.comum.erros.NaoEncontradoException;
import br.pucminas.aval.comum.seguranca.Cifrador;
import br.pucminas.aval.pagamentos.dominio.Reserva;
import br.pucminas.aval.pagamentos.dominio.StatusReserva;
import br.pucminas.aval.pagamentos.persistencia.RepositorioCaixa;
import br.pucminas.aval.pagamentos.pix.ProvedorPix;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Optional;

/**
 * RN15. The idempotency key ({pedidoId}:pix:{attempt}) decides: the same key never pays twice (T16), and the provider
 * receives it too. The row lock on the reservation keeps two calls with the same key from paying in parallel.
 */
@Service
public class Depositos {

    private final RepositorioCaixa repositorio;
    private final ProvedorPix provedor;
    private final Cifrador cifrador;
    private final Clock relogio;

    public Depositos(RepositorioCaixa repositorio, ProvedorPix provedor, Cifrador cifrador, Clock relogio) {
        this.repositorio = repositorio;
        this.provedor = provedor;
        this.cifrador = cifrador;
        this.relogio = relogio;
    }

    @Transactional
    public ResultadoPix depositar(Deposito deposito, String chaveIdempotencia) {
        Reserva reserva = repositorio.reservaDoPedidoParaAlterar(deposito.pedidoId())
                .orElseThrow(() -> new NaoEncontradoException("O pedido não tem reserva de caixa."));
        Optional<ResultadoPix> anterior = repositorio.transferenciaComChave(chaveIdempotencia);
        if (anterior.isPresent()) {
            return anterior.get();
        }
        if (reserva.status() != StatusReserva.RESERVADA) {
            throw new ConflitoException("A reserva do pedido está " + reserva.status() + ": nada a depositar.");
        }

        var transferencia = provedor.transferir(deposito.chave(), deposito.cpf(), deposito.valor(), chaveIdempotencia);
        ResultadoPix resultado = transferencia.paga()
                ? new ResultadoPix(StatusPix.PAGO, transferencia.idFimAFim(), null)
                : new ResultadoPix(StatusPix.FALHA_DEFINITIVA, null, transferencia.motivo());
        repositorio.registrarTransferencia(reserva.id(), cifrador.cifrarTexto(deposito.chave()), deposito.valor(),
                resultado, chaveIdempotencia, relogio.instant());
        if (resultado.pago()) {
            repositorio.mudarStatus(reserva.id(), StatusReserva.UTILIZADA, relogio.instant());
        }
        return resultado;
    }
}
