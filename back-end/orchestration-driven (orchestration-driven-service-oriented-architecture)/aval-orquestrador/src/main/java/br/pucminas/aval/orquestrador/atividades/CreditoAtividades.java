package br.pucminas.aval.orquestrador.atividades;

import br.pucminas.aval.api.credito.AberturaAnalise;
import br.pucminas.aval.api.credito.AnaliseAberta;
import br.pucminas.aval.api.credito.AvaliacaoFraude;
import br.pucminas.aval.api.credito.ConsultaBiro;
import br.pucminas.aval.api.credito.DecisaoPolitica;
import br.pucminas.aval.api.credito.EntradaPolitica;
import br.pucminas.aval.api.credito.ResultadoBiro;
import br.pucminas.aval.api.credito.ResultadoFraude;
import io.temporal.activity.ActivityInterface;

import java.util.UUID;

@ActivityInterface
public interface CreditoAtividades {

    ResultadoBiro consultarBiro(ConsultaBiro consulta);

    ResultadoFraude avaliarFraude(AvaliacaoFraude avaliacao);

    DecisaoPolitica aplicarPolitica(EntradaPolitica entrada);

    AnaliseAberta abrirAnaliseManual(AberturaAnalise abertura);

    void expirarAnaliseManual(UUID pedidoId);
}
