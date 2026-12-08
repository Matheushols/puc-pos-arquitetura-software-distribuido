package br.pucminas.volta.compras.aplicacao;

import br.pucminas.volta.compras.config.ComprasProperties;
import br.pucminas.volta.compras.dominio.LojaParceira;
import br.pucminas.volta.compras.persistencia.LojaParceiraRepository;
import br.pucminas.volta.compras.seguranca.Cifrador;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

/** RF02. The webhook secret is generated here, shown once to the administrator and stored encrypted. */
@Service
public class CadastroDeLojas {

    private static final int BYTES_SEGREDO = 32;

    private final LojaParceiraRepository lojas;
    private final Cifrador cifrador;
    private final SecureRandom aleatorio = new SecureRandom();

    public CadastroDeLojas(LojaParceiraRepository lojas, Cifrador cifrador) {
        this.lojas = lojas;
        this.cifrador = cifrador;
    }

    public record LojaCriada(LojaParceira loja, String segredoWebhook) {
    }

    @Transactional
    public LojaCriada cadastrar(String nome, BigDecimal percentual, BigDecimal teto) {
        String segredo = novoSegredo();
        LojaParceira loja = lojas.save(new LojaParceira(UUID.randomUUID(), nome.trim(), percentual, teto,
                cifrador.cifrar(segredo)));
        return new LojaCriada(loja, segredo);
    }

    @Transactional(readOnly = true)
    public List<LojaParceira> listar() {
        return lojas.findAll();
    }

    @Transactional
    public void garantir(ComprasProperties.LojaExemplo exemplo) {
        if (!lojas.existsById(exemplo.id())) {
            lojas.save(new LojaParceira(exemplo.id(), exemplo.nome(), exemplo.percentual(), exemplo.teto(),
                    cifrador.cifrar(exemplo.segredo())));
        }
    }

    private String novoSegredo() {
        byte[] bytes = new byte[BYTES_SEGREDO];
        aleatorio.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
