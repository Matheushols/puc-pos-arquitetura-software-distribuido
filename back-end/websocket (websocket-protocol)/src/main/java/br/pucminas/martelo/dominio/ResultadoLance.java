package br.pucminas.martelo.dominio;

import java.math.BigDecimal;

public sealed interface ResultadoLance {

    record Aceito(EventoLote evento) implements ResultadoLance {
    }

    record Recusado(MotivoRecusa motivo, BigDecimal valorAtual, BigDecimal proximoValido)
            implements ResultadoLance {
    }
}
