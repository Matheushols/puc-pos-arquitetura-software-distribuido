package br.pucminas.volta.engajamento.dominio;

import br.pucminas.volta.eventos.engajamento.Nivel;
import br.pucminas.volta.eventos.engajamento.NivelAlterado;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Everybody starts at Bronze. The level only changes through {@link #recalcular}. */
@Entity
@Table(name = "perfil")
public class PerfilEngajamento {

    @Id
    @Column(name = "usuario_id")
    private UUID usuarioId;
    @Enumerated(EnumType.STRING)
    private Nivel nivel;
    @Column(name = "total_doze_meses")
    private BigDecimal totalDozeMeses;
    @Column(name = "atualizado_em")
    private Instant atualizadoEm;

    protected PerfilEngajamento() {
    }

    public static PerfilEngajamento novo(UUID usuarioId, Instant agora) {
        PerfilEngajamento perfil = new PerfilEngajamento();
        perfil.usuarioId = usuarioId;
        perfil.nivel = Nivel.BRONZE;
        perfil.totalDozeMeses = new BigDecimal("0.00");
        perfil.atualizadoEm = agora;
        return perfil;
    }

    /** @return the event when the level changed; the total is always refreshed */
    public Optional<NivelAlterado> recalcular(BigDecimal novoTotal, Instant agora) {
        totalDozeMeses = novoTotal;
        atualizadoEm = agora;
        Nivel novo = TabelaDeNiveis.nivelPara(novoTotal);
        if (novo == nivel) {
            return Optional.empty();
        }
        Nivel anterior = nivel;
        nivel = novo;
        return Optional.of(new NivelAlterado(usuarioId, anterior, novo, TabelaDeNiveis.multiplicador(novo), novoTotal));
    }

    public UUID usuarioId() {
        return usuarioId;
    }

    public Nivel nivel() {
        return nivel;
    }

    public BigDecimal totalDozeMeses() {
        return totalDozeMeses;
    }
}
