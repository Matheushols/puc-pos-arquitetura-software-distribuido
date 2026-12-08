package br.pucminas.volta.compras.api;

import br.pucminas.volta.compras.dominio.Compra;
import br.pucminas.volta.compras.dominio.StatusCompra;
import br.pucminas.volta.compras.persistencia.CompraRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The purchases of a user, as Compras sees them. */
@RestController
public class CompraController {

    private final CompraRepository compras;

    public CompraController(CompraRepository compras) {
        this.compras = compras;
    }

    public record CompraDoUsuario(UUID compraId, UUID lojaId, String pedidoLoja, BigDecimal valor, StatusCompra status,
                                  Instant compradaEm, Instant decididaEm) {

        static CompraDoUsuario de(Compra compra) {
            return new CompraDoUsuario(compra.id(), compra.lojaId(), compra.pedidoLoja(), compra.valor(),
                    compra.status(), compra.compradaEm(), compra.decididaEm());
        }
    }

    @GetMapping("/api/v1/usuarios/{usuarioId}/compras")
    @Transactional(readOnly = true)
    public List<CompraDoUsuario> listar(@PathVariable UUID usuarioId) {
        return compras.findByUsuarioIdOrderByCompradaEmDesc(usuarioId).stream().map(CompraDoUsuario::de).toList();
    }
}
