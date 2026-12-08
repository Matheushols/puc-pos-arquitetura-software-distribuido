package br.pucminas.volta.cashback.api;

import br.pucminas.volta.cashback.dominio.CreditoCashback;
import br.pucminas.volta.cashback.dominio.StatusCashback;
import br.pucminas.volta.cashback.persistencia.CreditoCashbackRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Read-only view of the credits of a user (section 13: Cashback's api package only reads). */
@RestController
public class CashbackController {

    private final CreditoCashbackRepository creditos;

    public CashbackController(CreditoCashbackRepository creditos) {
        this.creditos = creditos;
    }

    public record Credito(UUID cashbackId, UUID compraId, BigDecimal valorCompra, BigDecimal multiplicador,
                          BigDecimal valor, StatusCashback status, Instant criadoEm, Instant atualizadoEm) {

        static Credito de(CreditoCashback credito) {
            return new Credito(credito.id(), credito.compraId(), credito.valorCompra(), credito.multiplicador(),
                    credito.valor(), credito.status(), credito.criadoEm(), credito.atualizadoEm());
        }
    }

    @GetMapping("/api/v1/usuarios/{usuarioId}/cashbacks")
    @Transactional(readOnly = true)
    public List<Credito> listar(@PathVariable UUID usuarioId) {
        return creditos.findByUsuarioIdOrderByCriadoEmDesc(usuarioId).stream().map(Credito::de).toList();
    }
}
