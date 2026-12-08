package br.pucminas.pulso.financeiro.negocio;

import br.pucminas.pulso.financeiro.dominio.MatriculaVigente;
import br.pucminas.pulso.financeiro.dominio.Mensalidade;
import br.pucminas.pulso.financeiro.dominio.StatusMensalidade;
import br.pucminas.pulso.financeiro.persistencia.MatriculaVigenteRepository;
import br.pucminas.pulso.financeiro.persistencia.MensalidadeRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * RF12 and RN16: the daily job reads the enrollments in force through Matriculas' view, with no call between services,
 * and creates each fee 10 days before it is due. Open fees follow the enrollment: pushed by freezes,
 * cancelled when the enrollment ends before they are due.
 */
@Service
public class ServicoGeracao {

    private final MatriculaVigenteRepository vigentes;
    private final MensalidadeRepository mensalidades;
    private final int diasAntecedencia;

    public ServicoGeracao(MatriculaVigenteRepository vigentes, MensalidadeRepository mensalidades,
                          @Value("${pulso.financeiro.dias-antecedencia-geracao}") int diasAntecedencia) {
        this.vigentes = vigentes;
        this.mensalidades = mensalidades;
        this.diasAntecedencia = diasAntecedencia;
    }

    @Transactional
    public void gerarProximas(LocalDate hoje) {
        Map<Long, MatriculaVigente> porMatricula = vigentes.findAll().stream()
                .filter(MatriculaVigente::cobravel)
                .collect(Collectors.toMap(MatriculaVigente::getMatriculaId, Function.identity()));
        cancelarAsDeMatriculasEncerradas(porMatricula, hoje);
        porMatricula.values().forEach(matricula -> {
            reprogramarAbertas(matricula);
            gerarAsQueChegaramNaJanela(matricula, hoje);
        });
    }

    private void gerarAsQueChegaramNaJanela(MatriculaVigente matricula, LocalDate hoje) {
        int ultima = mensalidades.ultimoNumero(matricula.getMatriculaId()).orElse(0);
        if (ultima == 0) {
            return; // the first fee is created with the enrollment, through the internal route
        }
        int proxima = ultima + 1;
        while (!hoje.isBefore(matricula.vencimentoDaMensalidade(proxima).minusDays(diasAntecedencia))) {
            mensalidades.save(Mensalidade.aberta(matricula.getMatriculaId(), matricula.getAlunoId(), proxima,
                    matricula.vencimentoDaMensalidade(proxima), matricula.getValorMensal()));
            proxima++;
        }
    }

    private void reprogramarAbertas(MatriculaVigente matricula) {
        mensalidades.findByMatriculaIdAndStatus(matricula.getMatriculaId(), StatusMensalidade.ABERTA)
                .forEach(aberta -> aberta.reprogramar(matricula.vencimentoDaMensalidade(aberta.getNumero())));
    }

    /** Fees already due stay owed (RN05). Only the ones not yet due are cancelled. */
    private void cancelarAsDeMatriculasEncerradas(Map<Long, MatriculaVigente> vigentesPorId, LocalDate hoje) {
        List<Mensalidade> abertas = mensalidades.findByStatusIn(List.of(StatusMensalidade.ABERTA));
        abertas.stream()
                .filter(aberta -> !vigentesPorId.containsKey(aberta.getMatriculaId()))
                .filter(aberta -> aberta.getVencimento().isAfter(hoje))
                .forEach(Mensalidade::cancelar);
    }
}
