package br.pucminas.plantao.modelo.dados;

import br.pucminas.plantao.modelo.entidades.Cor;
import br.pucminas.plantao.modelo.entidades.SinaisVitais;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * RF11: everything about one visit. This is the only place with the full name and the CPF (section 18), and only
 * the coordinator reaches it.
 */
public record HistoricoAtendimento(String senha, String nome, String nomeSocial, String cpf, LocalDate nascimento,
                                   Instant chegada, String status, String desfecho, TriagemRegistrada triagem,
                                   List<ReclassificacaoRegistrada> reclassificacoes,
                                   List<ChamadaRegistrada> chamadas, List<AcaoRegistrada> acoes) {

    public record TriagemRegistrada(String queixa, SinaisVitais sinais, Cor cor, String enfermeiro,
                                    Instant concluidaEm) {
    }

    public record ReclassificacaoRegistrada(Cor de, Cor para, String justificativa, String enfermeiro,
                                            Instant em) {
    }

    public record ChamadaRegistrada(String consultorio, int tentativa, String medico, String motivoForaDaOrdem,
                                    Instant em) {
    }

    public record AcaoRegistrada(String acao, String usuario, Instant em) {
    }
}
