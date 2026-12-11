package br.pucminas.aval.credito.aplicacao;

import br.pucminas.aval.api.credito.AvaliacaoFraude;
import br.pucminas.aval.api.credito.ConsultaBiro;
import br.pucminas.aval.api.credito.DecisaoPolitica;
import br.pucminas.aval.api.credito.EntradaPolitica;
import br.pucminas.aval.api.credito.ResultadoBiro;
import br.pucminas.aval.api.credito.ResultadoFraude;
import br.pucminas.aval.comum.seguranca.HashDeCpf;
import br.pucminas.aval.credito.biro.ClienteBiro;
import br.pucminas.aval.credito.dominio.PoliticaDeCredito;
import br.pucminas.aval.credito.dominio.RegrasDeFraude;
import br.pucminas.aval.credito.persistencia.RepositorioCredito;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** Bureau, anti-fraud and policy: three separate operations, so the orchestrator decides their order. */
@Service
public class Avaliacoes {

    private static final Duration JANELA_DE_FRAUDE = Duration.ofHours(24);

    private final ClienteBiro biro;
    private final RepositorioCredito repositorio;
    private final HashDeCpf hashDeCpf;
    private final Clock relogio;

    public Avaliacoes(ClienteBiro biro, RepositorioCredito repositorio, HashDeCpf hashDeCpf, Clock relogio) {
        this.biro = biro;
        this.repositorio = repositorio;
        this.hashDeCpf = hashDeCpf;
        this.relogio = relogio;
    }

    public ResultadoBiro consultarBiro(ConsultaBiro consulta) {
        ResultadoBiro resultado = biro.consultar(consulta.cpf());
        repositorio.registrarConsulta(consulta.pedidoId(), hashDeCpf.de(consulta.cpf()), resultado, relogio.instant());
        return resultado;
    }

    public ResultadoFraude avaliarFraude(AvaliacaoFraude avaliacao) {
        Instant desde = relogio.instant().minus(JANELA_DE_FRAUDE);
        long recentes = repositorio.pedidosDoCpfDesde(hashDeCpf.de(avaliacao.cpf()), avaliacao.pedidoId(), desde);
        return RegrasDeFraude.avaliar(avaliacao.valor(), avaliacao.renda(), recentes);
    }

    public DecisaoPolitica aplicarPolitica(EntradaPolitica entrada) {
        return repositorio.registrarDecisao(entrada.pedidoId(), PoliticaDeCredito.decidir(entrada));
    }
}
