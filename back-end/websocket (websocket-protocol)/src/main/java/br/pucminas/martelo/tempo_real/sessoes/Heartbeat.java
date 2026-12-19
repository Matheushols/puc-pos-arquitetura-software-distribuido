package br.pucminas.martelo.tempo_real.sessoes;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import br.pucminas.martelo.tempo_real.PropriedadesTempoReal;
import br.pucminas.martelo.tempo_real.protocolo.Protocolo;

/** Section 10.1: finds the connections that died without saying so, and the logins that ran out. */
@Component
class Heartbeat {

    private final RegistroSessoes registro;
    private final PropriedadesTempoReal propriedades;

    Heartbeat(RegistroSessoes registro, PropriedadesTempoReal propriedades) {
        this.registro = registro;
        this.propriedades = propriedades;
    }

    @Scheduled(fixedDelayString = "${martelo.tempo-real.verificacao:1s}")
    void verificar() {
        registro.todas().forEach(this::verificar);
    }

    private void verificar(SessaoCliente sessao) {
        if (sessao.loginExpirado()) {
            sessao.fechar(Protocolo.TOKEN_EXPIRADO);
        } else if (sessao.semPongHa(propriedades.semPong())) {
            sessao.fechar(Protocolo.SEM_PONG);
        } else {
            sessao.pingSeDevido(propriedades.ping());
        }
    }
}
