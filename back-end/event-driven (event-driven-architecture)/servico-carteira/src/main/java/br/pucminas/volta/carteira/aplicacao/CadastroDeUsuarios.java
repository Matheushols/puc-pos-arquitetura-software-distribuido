package br.pucminas.volta.carteira.aplicacao;

import br.pucminas.volta.carteira.dominio.Usuario;
import br.pucminas.volta.carteira.persistencia.UsuarioRepository;
import br.pucminas.volta.carteira.seguranca.Cifrador;
import br.pucminas.volta.eventos.Causa;
import br.pucminas.volta.eventos.carteira.UsuarioCadastrado;
import br.pucminas.volta.mensageria.publicacao.Publicador;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.text.Normalizer;
import java.time.Clock;
import java.util.Locale;
import java.util.UUID;

/**
 * RF01. The referral code is the first name plus three characters (RAFAEL-7K2), easy to say out loud.
 * {@code UsuarioCadastrado} carries only ids: e-mail and PIX key never leave this service.
 */
@Service
public class CadastroDeUsuarios {

    private static final String ALFABETO = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final int TAMANHO_SUFIXO = 3;
    private static final int MAXIMO_PREFIXO = 10;
    private static final int TENTATIVAS = 10;

    private final UsuarioRepository usuarios;
    private final Cifrador cifrador;
    private final Publicador publicador;
    private final Clock relogio;
    private final SecureRandom aleatorio = new SecureRandom();

    public CadastroDeUsuarios(UsuarioRepository usuarios, Cifrador cifrador, Publicador publicador, Clock relogio) {
        this.usuarios = usuarios;
        this.cifrador = cifrador;
        this.publicador = publicador;
        this.relogio = relogio;
    }

    public record NovoUsuario(String nome, String email, String chavePix, String codigoIndicacao) {
    }

    @Transactional
    public Usuario cadastrar(NovoUsuario novo) {
        String emailHash = cifrador.impressaoDigital(novo.email());
        if (usuarios.existsByEmailHash(emailHash)) {
            throw new EmailJaCadastradoException("Este e-mail já está cadastrado.");
        }
        UUID indicadoPor = indicador(novo.codigoIndicacao());
        Usuario usuario = usuarios.save(new Usuario(novo.nome().trim(), cifrador.cifrar(novo.email().trim()), emailHash,
                cifrador.cifrar(novo.chavePix().trim()), novoCodigo(novo.nome()), indicadoPor, relogio.instant()));
        publicador.publicar(new UsuarioCadastrado(usuario.id(), indicadoPor, usuario.criadoEm()), Causa.inicial());
        return usuario;
    }

    private UUID indicador(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            return null;
        }
        return usuarios.findByCodigoIndicacao(codigo.trim().toUpperCase(Locale.ROOT))
                .map(Usuario::id)
                .orElseThrow(() -> new CadastroRecusadoException("Código de indicação " + codigo + " não existe."));
    }

    private String novoCodigo(String nome) {
        String prefixo = prefixo(nome);
        for (int i = 0; i < TENTATIVAS; i++) {
            String codigo = prefixo + "-" + sufixo();
            if (!usuarios.existsByCodigoIndicacao(codigo)) {
                return codigo;
            }
        }
        throw new IllegalStateException("Não foi possível gerar um código de indicação livre para " + prefixo);
    }

    private static String prefixo(String nome) {
        String primeiroNome = nome.trim().split("\\s+")[0];
        String semAcento = Normalizer.normalize(primeiroNome, Normalizer.Form.NFD).replaceAll("[^A-Za-z]", "");
        String prefixo = semAcento.toUpperCase(Locale.ROOT);
        prefixo = prefixo.isEmpty() ? "VOLTA" : prefixo;
        return prefixo.length() > MAXIMO_PREFIXO ? prefixo.substring(0, MAXIMO_PREFIXO) : prefixo;
    }

    private String sufixo() {
        StringBuilder sufixo = new StringBuilder();
        for (int i = 0; i < TAMANHO_SUFIXO; i++) {
            sufixo.append(ALFABETO.charAt(aleatorio.nextInt(ALFABETO.length())));
        }
        return sufixo.toString();
    }
}
