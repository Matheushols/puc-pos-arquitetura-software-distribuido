package br.pucminas.plantao.apresentacao.historico;

import br.pucminas.plantao.apresentacao.Formatos;
import br.pucminas.plantao.apresentacao.observavel.ListaObservavel;
import br.pucminas.plantao.apresentacao.observavel.Propriedade;
import br.pucminas.plantao.modelo.dados.HistoricoAtendimento;
import br.pucminas.plantao.modelo.entidades.SinaisVitais;
import br.pucminas.plantao.modelo.relogio.Relogio;
import br.pucminas.plantao.modelo.servicos.ServicoHistorico;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.StringJoiner;
import java.util.UUID;

/**
 * RF11: the history of one visit, for the coordinator. It does not follow the model live: it is a record that is
 * read once, and opening it is audited by the model.
 */
public class HistoricoViewModel {

    private final ServicoHistorico servico;
    private final ZoneId fuso;

    private final Propriedade<String> titulo = new Propriedade<>("");
    private final Propriedade<String> paciente = new Propriedade<>("");
    private final Propriedade<String> documentos = new Propriedade<>("");
    private final Propriedade<String> situacao = new Propriedade<>("");
    private final ListaObservavel<LinhaHistorico> linhas = new ListaObservavel<>();

    public HistoricoViewModel(ServicoHistorico servico, Relogio relogio) {
        this.servico = servico;
        this.fuso = relogio.fuso();
    }

    public void carregar(UUID atendimentoId) {
        HistoricoAtendimento historico = servico.historico(atendimentoId);
        titulo.definir("Atendimento " + historico.senha());
        paciente.definir(historico.nomeSocial() == null ? historico.nome()
                : historico.nomeSocial() + " (registro civil: " + historico.nome() + ")");
        documentos.definir(documentos(historico));
        situacao.definir(historico.desfecho() == null ? historico.status()
                : historico.status() + " · " + historico.desfecho());
        linhas.substituir(linhasDoTempo(historico));
    }

    private String documentos(HistoricoAtendimento historico) {
        StringJoiner partes = new StringJoiner(" · ");
        partes.add("CPF " + (historico.cpf() == null ? "não informado" : Formatos.cpf(historico.cpf())));
        if (historico.nascimento() != null) {
            partes.add("nascimento " + Formatos.data(historico.nascimento()));
        }
        partes.add("chegada " + Formatos.dataHora(historico.chegada(), fuso));
        return partes.toString();
    }

    private List<LinhaHistorico> linhasDoTempo(HistoricoAtendimento historico) {
        List<Momento> momentos = new ArrayList<>();
        HistoricoAtendimento.TriagemRegistrada triagem = historico.triagem();
        if (triagem != null) {
            momentos.add(new Momento(triagem.concluidaEm(), "Triagem: " + triagem.cor().rotulo(),
                    triagem.enfermeiro(), triagem.queixa() + sinais(triagem.sinais())));
        }
        historico.reclassificacoes().forEach(r -> momentos.add(new Momento(r.em(),
                r.de() == r.para() ? "Reavaliação: mantém " + r.para().rotulo()
                        : "Reclassificação: " + r.de().rotulo() + " → " + r.para().rotulo(),
                r.enfermeiro(), r.justificativa())));
        historico.chamadas().forEach(c -> momentos.add(new Momento(c.em(),
                c.tentativa() + "ª chamada para o " + c.consultorio(), c.medico(),
                c.motivoForaDaOrdem() == null ? "" : "fora da ordem: " + c.motivoForaDaOrdem())));
        historico.acoes().forEach(a -> momentos.add(new Momento(a.em(), "Registro: " + a.acao(), a.usuario(), "")));
        return momentos.stream()
                .sorted(Comparator.comparing(Momento::em))
                .map(m -> new LinhaHistorico(Formatos.dataHora(m.em(), fuso), m.oQue(), m.quem(), m.detalhe()))
                .toList();
    }

    private static String sinais(SinaisVitais sinais) {
        StringJoiner partes = new StringJoiner(", ", " (", ")").setEmptyValue("");
        if (sinais.pressaoSistolica() != null && sinais.pressaoDiastolica() != null) {
            partes.add("PA " + sinais.pressaoSistolica() + "x" + sinais.pressaoDiastolica());
        }
        if (sinais.frequenciaCardiaca() != null) {
            partes.add("FC " + sinais.frequenciaCardiaca());
        }
        if (sinais.saturacao() != null) {
            partes.add("SpO2 " + sinais.saturacao() + "%");
        }
        if (sinais.temperatura() != null) {
            partes.add(sinais.temperatura().toPlainString().replace('.', ',') + " °C");
        }
        if (sinais.dor() != null) {
            partes.add("dor " + sinais.dor() + "/10");
        }
        return partes.toString();
    }

    public Propriedade<String> titulo() {
        return titulo;
    }

    public Propriedade<String> paciente() {
        return paciente;
    }

    public Propriedade<String> documentos() {
        return documentos;
    }

    public Propriedade<String> situacao() {
        return situacao;
    }

    public ListaObservavel<LinhaHistorico> linhas() {
        return linhas;
    }

    private record Momento(Instant em, String oQue, String quem, String detalhe) {
    }
}
