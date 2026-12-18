package br.pucminas.rotaviva.painel.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.google.protobuf.InvalidProtocolBufferException;
import com.google.rpc.BadRequest;

import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.protobuf.StatusProto;

/** gRPC statuses as HTTP answers, with the same mapping as grpc-gateway; field violations are kept. */
@RestControllerAdvice
class TratadorDeErros {

    record Violacao(String campo, String descricao) {
    }

    record Erro(String codigoGrpc, String mensagem, List<Violacao> violacoes) {
    }

    @ExceptionHandler(StatusRuntimeException.class)
    ResponseEntity<Erro> statusGrpc(StatusRuntimeException excecao) {
        Status status = excecao.getStatus();
        String mensagem = status.getDescription() != null ? status.getDescription()
                : "sem descricao do servico: a borda (Envoy) recusou a chamada antes de chegar a ele";
        Erro erro = new Erro(status.getCode().name(), mensagem, violacoes(excecao));
        return ResponseEntity.status(http(status.getCode())).body(erro);
    }

    static HttpStatus http(Status.Code codigo) {
        return switch (codigo) {
            case OK -> HttpStatus.OK;
            case INVALID_ARGUMENT, FAILED_PRECONDITION, OUT_OF_RANGE -> HttpStatus.BAD_REQUEST;
            case UNAUTHENTICATED -> HttpStatus.UNAUTHORIZED;
            case PERMISSION_DENIED -> HttpStatus.FORBIDDEN;
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case ALREADY_EXISTS, ABORTED -> HttpStatus.CONFLICT;
            case RESOURCE_EXHAUSTED -> HttpStatus.TOO_MANY_REQUESTS;
            case CANCELLED -> HttpStatus.REQUEST_TIMEOUT;
            case UNIMPLEMENTED -> HttpStatus.NOT_IMPLEMENTED;
            case UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
            case DEADLINE_EXCEEDED -> HttpStatus.GATEWAY_TIMEOUT;
            default -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }

    private static List<Violacao> violacoes(StatusRuntimeException excecao) {
        com.google.rpc.Status detalhado = StatusProto.fromThrowable(excecao);
        if (detalhado == null) {
            return List.of();
        }
        return detalhado.getDetailsList().stream()
                .filter(detalhe -> detalhe.is(BadRequest.class))
                .flatMap(detalhe -> desempacotar(detalhe).getFieldViolationsList().stream())
                .map(v -> new Violacao(v.getField(), v.getDescription()))
                .toList();
    }

    private static BadRequest desempacotar(com.google.protobuf.Any detalhe) {
        try {
            return detalhe.unpack(BadRequest.class);
        } catch (InvalidProtocolBufferException e) {
            return BadRequest.getDefaultInstance();
        }
    }
}
