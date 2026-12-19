package br.pucminas.martelo.api;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import br.pucminas.martelo.seguranca.Tiquetes;
import br.pucminas.martelo.seguranca.UsuarioDoToken;

/** RF03. */
@RestController
class TiqueteController {

    private final Tiquetes tiquetes;

    TiqueteController(Tiquetes tiquetes) {
        this.tiquetes = tiquetes;
    }

    record TiqueteEmitido(String ticket, long validoPorS) {
    }

    @PostMapping("/api/tiquetes-ws")
    ResponseEntity<TiqueteEmitido> emitir(@AuthenticationPrincipal Jwt jwt) {
        String tiquete = tiquetes.emitir(UsuarioDoToken.identidade(jwt));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new TiqueteEmitido(tiquete, tiquetes.validade().toSeconds()));
    }
}
