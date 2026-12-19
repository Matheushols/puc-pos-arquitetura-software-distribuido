package br.pucminas.martelo.aplicacao;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

import br.pucminas.martelo.aplicacao.portas.Compradores;
import br.pucminas.martelo.aplicacao.portas.Eventos;
import br.pucminas.martelo.aplicacao.portas.Habilitacoes;
import br.pucminas.martelo.aplicacao.portas.Lances;
import br.pucminas.martelo.aplicacao.portas.Lotes;
import br.pucminas.martelo.dominio.CodigoErro;
import br.pucminas.martelo.dominio.Comprador;
import br.pucminas.martelo.dominio.ErroDePregao;
import br.pucminas.martelo.dominio.Habilitacao;
import br.pucminas.martelo.dominio.Lance;
import br.pucminas.martelo.dominio.Lote;
import br.pucminas.martelo.dominio.ResultadoLance;

/** RF06. The lock on the lot decides between simultaneous bids (section 9.2). */
@Service
public class DarLance {

    private final Compradores compradores;
    private final Habilitacoes habilitacoes;
    private final Lotes lotes;
    private final Lances lances;
    private final Eventos eventos;
    private final RegistroDoPregao registro;
    private final TransactionOperations transacao;
    private final Clock relogio;
    private final Instancia instancia;

    DarLance(Compradores compradores, Habilitacoes habilitacoes, Lotes lotes, Lances lances, Eventos eventos,
             RegistroDoPregao registro, TransactionOperations transacao, Clock relogio, Instancia instancia) {
        this.compradores = compradores;
        this.habilitacoes = habilitacoes;
        this.lotes = lotes;
        this.lances = lances;
        this.eventos = eventos;
        this.registro = registro;
        this.transacao = transacao;
        this.relogio = relogio;
        this.instancia = instancia;
    }

    public RespostaLance executar(PedidoDeLance pedido) {
        Comprador comprador = compradores.porUsuario(pedido.usuarioId()).orElseThrow(DarLance::naoHabilitado);
        try {
            return transacao.execute(status -> disputar(pedido, comprador));
        } catch (DuplicateKeyException reenvioSimultaneo) {
            return transacao.execute(status -> disputar(pedido, comprador));
        }
    }

    private RespostaLance disputar(PedidoDeLance pedido, Comprador comprador) {
        Lote lote = lotes.travar(pedido.leilao(), pedido.lote())
                .orElseThrow(() -> new ErroDePregao(CodigoErro.LOTE_NAO_ENCONTRADO));
        Habilitacao habilitacao = habilitacoes.buscar(comprador.id(), lote.leilao().id())
                .filter(Habilitacao::aprovada).orElseThrow(DarLance::naoHabilitado);
        Optional<LanceRegistrado> anterior = lances.jaRegistrado(comprador.id(), pedido.idCliente());
        return anterior.isPresent()
                ? repetir(anterior.get(), lote)
                : julgar(pedido, comprador, habilitacao, lote);
    }

    private RespostaLance julgar(PedidoDeLance pedido, Comprador comprador, Habilitacao habilitacao, Lote lote) {
        Instant agora = relogio.instant();
        Lance lance = new Lance(UUID.randomUUID(), pedido.idCliente(), comprador.participante(), pedido.valor(),
                pedido.seqConhecida(), agora, instancia.nome());
        ResultadoLance resultado = lote.receber(lance, habilitacao, agora);
        lances.incluir(lote.id(), lance, resultado);
        return switch (resultado) {
            case ResultadoLance.Aceito aceito ->
                    new RespostaLance.Aceito(registro.registrar(lote, aceito.evento()));
            case ResultadoLance.Recusado recusado ->
                    new RespostaLance.Recusado(pedido.lote(), pedido.idCliente(), recusado);
        };
    }

    /** Same answer as the first time. For a refusal, with the current value of the lot. */
    private RespostaLance repetir(LanceRegistrado anterior, Lote lote) {
        if (!anterior.aceito()) {
            return new RespostaLance.Recusado(anterior.lote(), anterior.idCliente(), lote.recusar(anterior.motivo()));
        }
        var evento = eventos.depoisDe(anterior.leilao(), anterior.lote(), anterior.sequencia() - 1, 1).getFirst();
        return new RespostaLance.JaAceito(new EventoPublicado(anterior.leilao(), anterior.lote(), evento));
    }

    private static ErroDePregao naoHabilitado() {
        return new ErroDePregao(CodigoErro.NAO_HABILITADO);
    }
}
