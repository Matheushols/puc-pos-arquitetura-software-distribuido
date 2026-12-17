package br.pucminas.rotaviva.monitoramento.avaliacao;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import br.pucminas.rotaviva.monitoramento.v1.Alerta;
import br.pucminas.rotaviva.plataforma.fluxo.FluxoDoAssinante;

/** Every new alert and status change goes to the AcompanharAlertas subscribers (RF08). */
@Component
public class DistribuidorAlertas {

    private record Assinatura(int veiculoId, FluxoDoAssinante<Alerta> fluxo) {
        boolean interessa(Alerta alerta) {
            return veiculoId == 0 || veiculoId == alerta.getVeiculoId();
        }
    }

    private final Set<Assinatura> assinaturas = ConcurrentHashMap.newKeySet();

    public void assinar(int veiculoId, FluxoDoAssinante<Alerta> fluxo) {
        Assinatura assinatura = new Assinatura(veiculoId, fluxo);
        assinaturas.add(assinatura);
        fluxo.aoEncerrar(() -> assinaturas.remove(assinatura));
    }

    /** Publishes after the commit, so nobody sees an alert that a rollback would undo. */
    public void publicarDepoisDoCommit(Alerta alerta) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            publicar(alerta);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                publicar(alerta);
            }
        });
    }

    private void publicar(Alerta alerta) {
        assinaturas.stream().filter(assinatura -> assinatura.interessa(alerta))
                .forEach(assinatura -> assinatura.fluxo().enviar(alerta));
    }
}
