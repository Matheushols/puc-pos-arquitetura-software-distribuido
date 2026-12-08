package br.pucminas.volta.engajamento.api;

import br.pucminas.volta.engajamento.aplicacao.PerfilNaoEncontradoException;
import br.pucminas.volta.engajamento.aplicacao.RankingMensal;
import br.pucminas.volta.engajamento.dominio.PerfilEngajamento;
import br.pucminas.volta.engajamento.dominio.TabelaDeNiveis;
import br.pucminas.volta.engajamento.persistencia.PerfilRepository;
import br.pucminas.volta.eventos.engajamento.Nivel;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

/** RF09 and RF11. The ranking shows ids only: names live in Carteira. */
@RestController
public class EngajamentoController {

    private final PerfilRepository perfis;
    private final RankingMensal ranking;

    public EngajamentoController(PerfilRepository perfis, RankingMensal ranking) {
        this.perfis = perfis;
        this.ranking = ranking;
    }

    public record NivelDoUsuario(UUID usuarioId, Nivel nivel, BigDecimal multiplicador, BigDecimal totalDozeMeses,
                                 Nivel proximoNivel, BigDecimal faltaParaOProximo) {

        static NivelDoUsuario de(PerfilEngajamento perfil) {
            Nivel proximo = TabelaDeNiveis.proximo(perfil.nivel()).orElse(null);
            BigDecimal falta = proximo == null ? null
                    : TabelaDeNiveis.piso(proximo).subtract(perfil.totalDozeMeses()).max(BigDecimal.ZERO);
            return new NivelDoUsuario(perfil.usuarioId(), perfil.nivel(), TabelaDeNiveis.multiplicador(perfil.nivel()),
                    perfil.totalDozeMeses(), proximo, falta);
        }
    }

    public record RankingDoMes(YearMonth mes, List<RankingMensal.Posicao> posicoes) {
    }

    @GetMapping("/api/v1/usuarios/{usuarioId}/nivel")
    @Transactional(readOnly = true)
    public NivelDoUsuario nivel(@PathVariable UUID usuarioId) {
        return perfis.findById(usuarioId).map(NivelDoUsuario::de)
                .orElseThrow(() -> new PerfilNaoEncontradoException("Usuário " + usuarioId + " não encontrado."));
    }

    @GetMapping("/api/v1/ranking/{mes}")
    public RankingDoMes ranking(@PathVariable YearMonth mes) {
        return new RankingDoMes(mes, ranking.top10(mes));
    }
}
