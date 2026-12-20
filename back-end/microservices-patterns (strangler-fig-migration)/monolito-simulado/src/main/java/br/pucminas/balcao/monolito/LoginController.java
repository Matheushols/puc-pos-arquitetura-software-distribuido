package br.pucminas.balcao.monolito;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
class LoginController {

    private final JdbcTemplate jdbc;
    private final Tokens tokens;
    private final BCryptPasswordEncoder senhas = new BCryptPasswordEncoder();
    private final String senhaDeNinguem = senhas.encode(UUID.randomUUID().toString());

    LoginController(JdbcTemplate jdbc, Tokens tokens) {
        this.jdbc = jdbc;
        this.tokens = tokens;
    }

    record Login(String usuario, String senha) {
    }

    private record Conta(Tokens.Usuario usuario, String senha) {
    }

    @PostMapping("/api/login")
    Map<String, Object> entrar(@RequestBody Login login) {
        Conta conta = jdbc.query("SELECT * FROM usuario WHERE nm_login = ?", (linha, n) -> new Conta(
                        new Tokens.Usuario(linha.getObject("id_usuario", UUID.class), linha.getString("nm_usuario"),
                                linha.getString("tp_papel"), linha.getString("nr_cpf"),
                                linha.getObject("cd_loja", Integer.class), linha.getString("nr_crf")),
                        linha.getString("ds_senha")), login.usuario())
                .stream().findFirst().orElse(null);
        // An unknown login costs the same time as a wrong password.
        boolean senhaCerta = senhas.matches(String.valueOf(login.senha()), conta == null ? senhaDeNinguem : conta.senha());
        if (conta == null || !senhaCerta) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuário ou senha inválidos.");
        }
        return Map.of("token", tokens.emitir(conta.usuario()), "expiraEmSegundos", Tokens.VALIDADE.toSeconds());
    }

    /** What the gateway and the services need to validate a token: the issuer and the public key. */
    @GetMapping("/.well-known/openid-configuration")
    Map<String, Object> descoberta() {
        return Map.of("issuer", tokens.emissor(), "jwks_uri", tokens.emissor() + "/jwks.json",
                "authorization_endpoint", tokens.emissor() + "/api/login",
                "token_endpoint", tokens.emissor() + "/api/login",
                "response_types_supported", List.of("token"), "subject_types_supported", List.of("public"),
                "id_token_signing_alg_values_supported", List.of("RS256"));
    }

    @GetMapping("/jwks.json")
    Map<String, Object> chaves() {
        return tokens.chavesPublicas().toJSONObject();
    }
}
