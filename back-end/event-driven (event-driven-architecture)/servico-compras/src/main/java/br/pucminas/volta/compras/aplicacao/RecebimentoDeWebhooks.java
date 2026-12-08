package br.pucminas.volta.compras.aplicacao;

import br.pucminas.volta.compras.config.ComprasProperties;
import br.pucminas.volta.compras.dominio.LojaParceira;
import br.pucminas.volta.compras.persistencia.LojaParceiraRepository;
import br.pucminas.volta.compras.seguranca.AssinaturaDeWebhook;
import br.pucminas.volta.compras.seguranca.Cifrador;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.UUID;

/**
 * RF03: signature first, then the per-store limit, then the notice itself. The webhook answers as soon as the
 * purchase and its event are committed; nobody downstream is waited for.
 */
@Service
public class RecebimentoDeWebhooks {

    private final LojaParceiraRepository lojas;
    private final ComprasDaLoja compras;
    private final LimiteDeWebhooks limite;
    private final Cifrador cifrador;
    private final ObjectMapper json;
    private final Clock relogio;
    private final ComprasProperties propriedades;

    public RecebimentoDeWebhooks(LojaParceiraRepository lojas, ComprasDaLoja compras, LimiteDeWebhooks limite,
                                 Cifrador cifrador, ObjectMapper json, Clock relogio, ComprasProperties propriedades) {
        this.lojas = lojas;
        this.compras = compras;
        this.limite = limite;
        this.cifrador = cifrador;
        this.json = json;
        this.relogio = relogio;
        this.propriedades = propriedades;
    }

    public ResultadoDoAviso receber(UUID lojaId, String timestamp, String assinatura, String corpo) {
        LojaParceira loja = autenticar(lojaId, timestamp, assinatura, corpo);
        limite.contar(loja.id());
        AvisoDaLoja aviso = ler(corpo);
        return switch (aviso.tipo()) {
            case COMPRA_FEITA -> registrar(loja, aviso);
            case CONFIRMADA -> compras.confirmar(loja, aviso);
            case CANCELADA -> compras.cancelar(loja, aviso);
        };
    }

    /** Two copies of the same notice at the same time: the unique (store, order) pair lets only one through. */
    private ResultadoDoAviso registrar(LojaParceira loja, AvisoDaLoja aviso) {
        try {
            return compras.registrar(loja, aviso);
        } catch (DataIntegrityViolationException corridaPerdida) {
            return compras.jaRegistrada(loja, aviso.pedido());
        }
    }

    private LojaParceira autenticar(UUID lojaId, String timestamp, String assinatura, String corpo) {
        return lojas.findById(lojaId)
                .filter(LojaParceira::ativa)
                .filter(loja -> AssinaturaDeWebhook.confere(cifrador.decifrar(loja.segredoWebhookCifrado()),
                        timestamp, assinatura, corpo, relogio.instant(), propriedades.toleranciaAssinatura()))
                .orElseThrow(() -> new NaoAutenticadoException("Assinatura do webhook ausente, inválida ou expirada."));
    }

    private AvisoDaLoja ler(String corpo) {
        try {
            return json.readValue(corpo, AvisoDaLoja.class).validado();
        } catch (JsonProcessingException e) {
            throw new AvisoInvalidoException("Corpo do webhook não é um aviso válido.");
        }
    }
}
