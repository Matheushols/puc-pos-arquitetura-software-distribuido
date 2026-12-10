package br.pucminas.plateia.unidade.erro;

import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Map;

/** The refusals of section 16, with the titles the buyer sees. */
public final class Erros {

    private Erros() {
    }

    public static ErroNegocio aguardeSuaVez(String detalhe) {
        return new ErroNegocio(HttpStatus.FORBIDDEN, "aguarde-sua-vez", "Aguarde a sua vez na fila", detalhe);
    }

    public static ErroNegocio lugarIndisponivel(String lugarId, List<String> sugestoes) {
        return new ErroNegocio(HttpStatus.CONFLICT, "lugar-indisponivel", "Lugar indisponível",
                "O lugar " + lugarId + " já foi reservado ou vendido.",
                Map.of("lugarId", lugarId, "sugestoes", sugestoes));
    }

    public static ErroNegocio setorEsgotado(String setorId) {
        return new ErroNegocio(HttpStatus.CONFLICT, "setor-esgotado", "Setor esgotado",
                "Não há ingressos disponíveis no setor " + setorId + ".");
    }

    public static ErroNegocio limiteCpf() {
        return new ErroNegocio(HttpStatus.UNPROCESSABLE_ENTITY, "limite-cpf", "Limite por CPF atingido",
                "Cada CPF pode ter no máximo 4 ingressos por show, somando reservas ativas e compras.");
    }

    public static ErroNegocio cotaMeiaEsgotada(int cotaMeia) {
        return new ErroNegocio(HttpStatus.CONFLICT, "cota-meia-esgotada", "Meia-entrada esgotada",
                "A cota legal de meia-entrada (%s ingressos, 40%% da lotação) foi atingida. "
                        .formatted(String.format(new java.util.Locale("pt", "BR"), "%,d", cotaMeia))
                        + "Os lugares continuam disponíveis como inteira.");
    }

    public static ErroNegocio reservaExpirada(String reservaId) {
        return new ErroNegocio(HttpStatus.GONE, "reserva-expirada", "Reserva expirada",
                "A reserva " + reservaId + " passou do prazo de pagamento.");
    }

    public static ErroNegocio pedidoInvalido(String detalhe) {
        return new ErroNegocio(HttpStatus.UNPROCESSABLE_ENTITY, "pedido-invalido", "Pedido inválido", detalhe);
    }

    public static ErroNegocio naoEncontrado(String detalhe) {
        return new ErroNegocio(HttpStatus.NOT_FOUND, "nao-encontrado", "Não encontrado", detalhe);
    }

    public static ErroNegocio conflito(String tipo, String titulo, String detalhe) {
        return new ErroNegocio(HttpStatus.CONFLICT, tipo, titulo, detalhe);
    }

    public static ErroNegocio bombaIndisponivel() {
        return new ErroNegocio(HttpStatus.SERVICE_UNAVAILABLE, "bomba-indisponivel",
                "Venda temporariamente indisponível",
                "As mudanças ainda não puderam ser enviadas ao Kafka. Tente de novo em instantes.");
    }

    public static ErroNegocio naoAutorizado(String detalhe) {
        return new ErroNegocio(HttpStatus.UNAUTHORIZED, "nao-autorizado", "Não autorizado", detalhe);
    }
}
