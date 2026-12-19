package br.pucminas.martelo.tempo_real.protocolo;

import org.springframework.web.socket.CloseStatus;

/** Version and close codes of martelo.v1 (section 17.2). */
public final class Protocolo {

    public static final String VERSAO = "martelo.v1";

    public static final CloseStatus TIQUETE_INVALIDO = new CloseStatus(4001, "tiquete invalido ou expirado");
    public static final CloseStatus TOKEN_EXPIRADO = new CloseStatus(4003, "token expirado");
    public static final CloseStatus CLIENTE_LENTO = new CloseStatus(4008, "cliente lento");
    public static final CloseStatus MENSAGENS_DEMAIS = new CloseStatus(4029, "mensagens demais por segundo");
    public static final CloseStatus SERVIDOR_SAINDO = CloseStatus.GOING_AWAY.withReason("servidor saindo");
    public static final CloseStatus SEM_PONG = CloseStatus.GOING_AWAY.withReason("sem resposta ao ping");
    public static final CloseStatus SAIU = CloseStatus.NORMAL.withReason("saiu do leilao");
    public static final CloseStatus ERRO_INTERNO = CloseStatus.SERVER_ERROR.withReason("erro interno");

    private Protocolo() {
    }
}
