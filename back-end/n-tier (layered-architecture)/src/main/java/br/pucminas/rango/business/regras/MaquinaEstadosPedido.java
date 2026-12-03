package br.pucminas.rango.business.regras;

import br.pucminas.rango.business.excecao.RegraNegocioException;
import br.pucminas.rango.business.excecao.TransicaoInvalidaException;
import br.pucminas.rango.model.AtorStatus;
import br.pucminas.rango.model.StatusPedido;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

import static br.pucminas.rango.model.StatusPedido.CANCELADO;
import static br.pucminas.rango.model.StatusPedido.CONFIRMADO;
import static br.pucminas.rango.model.StatusPedido.CRIADO;
import static br.pucminas.rango.model.StatusPedido.EM_PREPARO;
import static br.pucminas.rango.model.StatusPedido.ENTREGUE;
import static br.pucminas.rango.model.StatusPedido.SAIU_PARA_ENTREGA;

/** RN15 and RN16: the only place that knows which status changes are allowed and who makes them. */
public final class MaquinaEstadosPedido {

    private static final int MOTIVO_MINIMO = 5;
    private static final int MOTIVO_MAXIMO = 200;

    private static final Map<AcaoPedido, Regra> REGRAS = new EnumMap<>(Map.of(
            AcaoPedido.CONFIRMAR, new Regra(Set.of(CRIADO), CONFIRMADO, AtorStatus.RESTAURANTE, "confirmado"),
            AcaoPedido.INICIAR_PREPARO, new Regra(Set.of(CONFIRMADO), EM_PREPARO, AtorStatus.RESTAURANTE, "colocado em preparo"),
            AcaoPedido.DESPACHAR, new Regra(Set.of(EM_PREPARO), SAIU_PARA_ENTREGA, AtorStatus.RESTAURANTE, "despachado"),
            AcaoPedido.ENTREGAR, new Regra(Set.of(SAIU_PARA_ENTREGA), ENTREGUE, AtorStatus.RESTAURANTE, "entregue"),
            AcaoPedido.CANCELAR, new Regra(Set.of(CRIADO, CONFIRMADO), CANCELADO, AtorStatus.CLIENTE, "cancelado"),
            AcaoPedido.RECUSAR, new Regra(Set.of(CRIADO), CANCELADO, AtorStatus.RESTAURANTE, "recusado"),
            AcaoPedido.EXPIRAR, new Regra(Set.of(CRIADO), CANCELADO, AtorStatus.SISTEMA, "cancelado automaticamente")));

    public Transicao validar(Long pedidoId, StatusPedido statusAtual, AcaoPedido acao) {
        Regra regra = REGRAS.get(acao);
        if (!regra.origens().contains(statusAtual)) {
            throw new TransicaoInvalidaException(pedidoId, statusAtual, regra.participio());
        }
        return new Transicao(regra.destino(), regra.ator());
    }

    public void validarMotivo(String motivo) {
        int tamanho = motivo == null ? 0 : motivo.strip().length();
        if (tamanho < MOTIVO_MINIMO || tamanho > MOTIVO_MAXIMO) {
            throw new RegraNegocioException("O motivo deve ter entre %d e %d caracteres."
                    .formatted(MOTIVO_MINIMO, MOTIVO_MAXIMO));
        }
    }

    public record Transicao(StatusPedido destino, AtorStatus ator) {
    }

    private record Regra(Set<StatusPedido> origens, StatusPedido destino, AtorStatus ator, String participio) {
    }
}
