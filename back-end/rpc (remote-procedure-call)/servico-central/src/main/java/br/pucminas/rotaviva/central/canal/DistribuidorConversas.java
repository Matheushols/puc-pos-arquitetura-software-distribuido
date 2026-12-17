package br.pucminas.rotaviva.central.canal;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import br.pucminas.rotaviva.central.v1.EventoConversa;
import br.pucminas.rotaviva.plataforma.fluxo.FluxoDoAssinante;

/** What drivers send, to the operators following AcompanharConversas. */
@Component
public class DistribuidorConversas {

    private record Assinatura(long motoristaId, FluxoDoAssinante<EventoConversa> fluxo) {
    }

    private final Set<Assinatura> assinaturas = ConcurrentHashMap.newKeySet();

    public void assinar(long motoristaId, FluxoDoAssinante<EventoConversa> fluxo) {
        Assinatura assinatura = new Assinatura(motoristaId, fluxo);
        assinaturas.add(assinatura);
        fluxo.aoEncerrar(() -> assinaturas.remove(assinatura));
    }

    public void publicar(EventoConversa evento) {
        assinaturas.stream()
                .filter(assinatura -> assinatura.motoristaId() == 0 || assinatura.motoristaId() == evento.getMotoristaId())
                .forEach(assinatura -> assinatura.fluxo().enviar(evento));
    }
}
