package br.pucminas.aval.orquestrador.atividades;

import br.pucminas.aval.api.contratos.Ativacao;
import br.pucminas.aval.api.contratos.ContratoGerado;
import br.pucminas.aval.api.contratos.EnvelopeEnviado;
import br.pucminas.aval.api.contratos.NovoContrato;
import io.temporal.activity.ActivityInterface;

import java.util.UUID;

@ActivityInterface
public interface ContratosAtividades {

    ContratoGerado gerarContrato(NovoContrato contrato);

    EnvelopeEnviado enviarParaAssinatura(UUID pedidoId);

    void cancelarEnvelope(UUID pedidoId);

    void cancelarContrato(UUID pedidoId);

    ContratoGerado ativarComCronograma(UUID pedidoId, Ativacao ativacao);
}
