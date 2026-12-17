package br.pucminas.rotaviva.plataforma.erros;

import java.util.List;

import com.google.protobuf.Any;
import com.google.rpc.BadRequest;
import com.google.rpc.BadRequest.FieldViolation;

import io.grpc.Status;
import io.grpc.StatusException;
import io.grpc.StatusRuntimeException;
import io.grpc.protobuf.StatusProto;

/**
 * A business or access error with its gRPC status code (section 10.2). Invalid arguments carry the
 * rich error model: google.rpc.Status with BadRequest.FieldViolation, so the client knows which field failed.
 */
public final class ErroRpc extends RuntimeException {

    private final Status.Code codigo;
    private final List<FieldViolation> violacoes;

    private ErroRpc(Status.Code codigo, String mensagem, List<FieldViolation> violacoes) {
        super(mensagem);
        this.codigo = codigo;
        this.violacoes = violacoes;
    }

    public static ErroRpc argumentoInvalido(String campo, String motivo) {
        FieldViolation violacao = FieldViolation.newBuilder().setField(campo).setDescription(motivo).build();
        return new ErroRpc(Status.Code.INVALID_ARGUMENT, campo + ": " + motivo, List.of(violacao));
    }

    public static ErroRpc naoEncontrado(String mensagem) {
        return new ErroRpc(Status.Code.NOT_FOUND, mensagem, List.of());
    }

    public static ErroRpc jaExiste(String mensagem) {
        return new ErroRpc(Status.Code.ALREADY_EXISTS, mensagem, List.of());
    }

    public static ErroRpc permissaoNegada(String mensagem) {
        return new ErroRpc(Status.Code.PERMISSION_DENIED, mensagem, List.of());
    }

    public static ErroRpc naoAutenticado(String mensagem) {
        return new ErroRpc(Status.Code.UNAUTHENTICATED, mensagem, List.of());
    }

    public static ErroRpc recursoEsgotado(String mensagem) {
        return new ErroRpc(Status.Code.RESOURCE_EXHAUSTED, mensagem, List.of());
    }

    public static ErroRpc precondicaoFalhou(String mensagem) {
        return new ErroRpc(Status.Code.FAILED_PRECONDITION, mensagem, List.of());
    }

    public Status.Code codigo() {
        return codigo;
    }

    public StatusRuntimeException paraStatus() {
        com.google.rpc.Status.Builder status = com.google.rpc.Status.newBuilder()
                .setCode(codigo.value())
                .setMessage(getMessage());
        if (!violacoes.isEmpty()) {
            status.addDetails(Any.pack(BadRequest.newBuilder().addAllFieldViolations(violacoes).build()));
        }
        return StatusProto.toStatusRuntimeException(status.build());
    }

    /**
     * Translates whatever a service threw into what goes to the client: business errors keep their code,
     * gRPC statuses pass through and anything else becomes INTERNAL without the internal message.
     */
    public static StatusRuntimeException traduzir(Throwable erro) {
        if (erro instanceof ErroRpc erroRpc) {
            return erroRpc.paraStatus();
        }
        if (erro instanceof StatusRuntimeException status) {
            return status;
        }
        if (erro instanceof StatusException status) {
            return new StatusRuntimeException(status.getStatus(), status.getTrailers());
        }
        return Status.INTERNAL.withDescription("erro inesperado").withCause(erro).asRuntimeException();
    }
}
