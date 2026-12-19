package br.pucminas.garagem.interacoes.graphql;

import java.math.BigDecimal;
import java.time.Instant;

import org.springframework.graphql.data.method.annotation.ContextValue;
import org.springframework.graphql.data.method.annotation.SubscriptionMapping;
import org.springframework.stereotype.Controller;

import br.pucminas.garagem.interacoes.dominio.AlertaDePreco;
import br.pucminas.garagem.interacoes.dominio.Proposta;
import br.pucminas.garagem.interacoes.eventos.Entregas;
import br.pucminas.garagem.plataforma.identidade.Identidade;
import reactor.core.publisher.Flux;

/** Live events. The user comes from the verified token, so nobody can subscribe on behalf of another person. */
@Controller
class SubscriptionController {

    private final Entregas entregas;

    SubscriptionController(Entregas entregas) {
        this.entregas = entregas;
    }

    record PrecoAlterado(Anuncio anuncio, BigDecimal precoAnterior, BigDecimal precoNovo, Instant alteradoEm) {

        static PrecoAlterado de(AlertaDePreco alerta) {
            return new PrecoAlterado(new Anuncio(alerta.anuncioId()), alerta.precoAnterior(), alerta.precoNovo(),
                    alerta.alteradoEm());
        }
    }

    @SubscriptionMapping
    Flux<PrecoAlterado> precoAlterado(@ContextValue Identidade identidade) {
        return entregas.quedasDePreco(identidade.exigirLogin()).map(PrecoAlterado::de);
    }

    @SubscriptionMapping
    Flux<Proposta> propostaRecebida(@ContextValue Identidade identidade) {
        return entregas.propostasRecebidas(identidade.exigirVendedor());
    }
}
