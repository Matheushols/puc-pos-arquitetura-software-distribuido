package br.pucminas.martelo.tempo_real.protocolo;

import java.math.BigDecimal;
import java.util.Map;

/** Section 8.2, already validated. */
public sealed interface MensagemCliente {

    String leilao();

    record Entrar(String leilao, Map<Integer, Long> ultimaSequencia) implements MensagemCliente {
    }

    record Sair(String leilao) implements MensagemCliente {
    }

    record DarLance(String leilao, int lote, BigDecimal valor, String idCliente, Long seqConhecida)
            implements MensagemCliente {
    }

    record Conduzir(Comando comando, String leilao, int lote) implements MensagemCliente {
    }

    enum Comando {
        ABRIR_LOTE, PAUSAR_LOTE, RETOMAR_LOTE, ENCERRAR_LOTE
    }
}
