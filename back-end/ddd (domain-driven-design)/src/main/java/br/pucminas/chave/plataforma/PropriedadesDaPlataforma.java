package br.pucminas.chave.plataforma;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/** The technical settings under {@code chave}; each context binds its own business settings separately. */
@ConfigurationProperties("chave")
public record PropriedadesDaPlataforma(
        ZoneId fuso,
        String chaveCifraDados,
        String webhookSecret,
        String senhaInicial,
        String emailRemetente,
        Relogio relogio,
        List<Usuario> usuarios) {

    public record Relogio(String inicio, boolean ajustavel) {
    }

    public record Usuario(String login, UUID pessoaId, String nome, String email, List<String> papeis) {

        public List<String> papeis() {
            return papeis == null ? List.of() : papeis;
        }
    }
}
