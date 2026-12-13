package br.pucminas.navalha.web.seguranca;

import br.pucminas.navalha.NavalhaProperties;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Section 18 (Identification and Authentication Failures): after too many wrong passwords in a row, the e-mail is
 * locked for a while. Kept in memory: a restart clears it, which is acceptable for a single instance.
 */
@Component
public class TentativasDeLogin {

    private record Registro(int falhas, Instant bloqueadoAte) {
    }

    private final Map<String, Registro> registros = new ConcurrentHashMap<>();
    private final int limite;
    private final Duration bloqueio;
    private final Clock relogio;

    public TentativasDeLogin(NavalhaProperties propriedades, Clock relogio) {
        this.limite = propriedades.painel().tentativasLogin();
        this.bloqueio = Duration.ofMinutes(propriedades.painel().bloqueioLoginMinutos());
        this.relogio = relogio;
    }

    public boolean bloqueado(String email) {
        Registro registro = registros.get(chave(email));
        return registro != null && registro.bloqueadoAte() != null && relogio.instant().isBefore(registro.bloqueadoAte());
    }

    @EventListener
    public void aoFalhar(AuthenticationFailureBadCredentialsEvent evento) {
        registros.merge(chave(evento.getAuthentication().getName()), new Registro(1, null), this::somar);
    }

    @EventListener
    public void aoEntrar(AuthenticationSuccessEvent evento) {
        registros.remove(chave(evento.getAuthentication().getName()));
    }

    private Registro somar(Registro atual, Registro nova) {
        int falhas = atual.falhas() + nova.falhas();
        return falhas >= limite ? new Registro(0, relogio.instant().plus(bloqueio)) : new Registro(falhas, atual.bloqueadoAte());
    }

    private static String chave(String email) {
        return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
    }
}
