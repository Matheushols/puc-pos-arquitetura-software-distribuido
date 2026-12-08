package br.pucminas.pulso.aulas.negocio;

import br.pucminas.pulso.aulas.dominio.Aula;
import br.pucminas.pulso.aulas.dominio.Modalidade;
import br.pucminas.pulso.aulas.dominio.Reserva;
import br.pucminas.pulso.aulas.negocio.erros.OperacaoNaoPermitidaException;
import br.pucminas.pulso.aulas.negocio.erros.RecursoNaoEncontradoException;
import br.pucminas.pulso.aulas.persistencia.AulaRepository;
import br.pucminas.pulso.aulas.persistencia.ModalidadeRepository;
import br.pucminas.pulso.aulas.persistencia.ReservaRepository;
import br.pucminas.pulso.aulas.persistencia.SituacaoParaReservaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/** RF05 and RF06: class types, the schedule, and the classes of a day with spots and queue. */
@Service
public class ServicoGrade {

    private final ModalidadeRepository modalidades;
    private final AulaRepository aulas;
    private final ReservaRepository reservas;
    private final SituacaoParaReservaRepository situacoes;

    public ServicoGrade(ModalidadeRepository modalidades, AulaRepository aulas, ReservaRepository reservas,
                        SituacaoParaReservaRepository situacoes) {
        this.modalidades = modalidades;
        this.aulas = aulas;
        this.reservas = reservas;
        this.situacoes = situacoes;
    }

    @Transactional
    public Modalidade cadastrarModalidade(String nome, int duracaoMin) {
        if (modalidades.existsByNomeIgnoreCase(nome)) {
            throw new OperacaoNaoPermitidaException("Já existe a modalidade " + nome + ".");
        }
        return modalidades.save(new Modalidade(nome, duracaoMin));
    }

    @Transactional(readOnly = true)
    public List<Modalidade> listarModalidades() {
        return modalidades.findAll();
    }

    @Transactional
    public Aula cadastrarAula(Long modalidadeId, Long unidadeId, String professor, Instant inicio, int capacidade) {
        Modalidade modalidade = modalidades.findById(modalidadeId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Modalidade %d não encontrada.".formatted(modalidadeId)));
        fuso(unidadeId);
        return aulas.save(new Aula(modalidade, unidadeId, professor, inicio, capacidade));
    }

    @Transactional(readOnly = true)
    public List<AulaNaGrade> aulasDoDia(Long unidadeId, LocalDate data) {
        ZoneId fuso = fuso(unidadeId);
        Instant de = data.atStartOfDay(fuso).toInstant();
        Instant ate = data.plusDays(1).atStartOfDay(fuso).toInstant();
        return aulas.findByUnidadeIdAndInicioGreaterThanEqualAndInicioLessThanOrderByInicio(unidadeId, de, ate).stream()
                .map(this::naGrade)
                .toList();
    }

    @Transactional(readOnly = true)
    public AulaNaGrade buscar(Long aulaId) {
        return naGrade(aulas.findById(aulaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aula %d não encontrada.".formatted(aulaId))));
    }

    ZoneId fuso(Long unidadeId) {
        return situacoes.fusoDaUnidade(unidadeId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Unidade %d não encontrada.".formatted(unidadeId)));
    }

    private AulaNaGrade naGrade(Aula aula) {
        List<Reserva> daAula = reservas.findByAulaId(aula.getId());
        int confirmadas = (int) daAula.stream().filter(Reserva::confirmada).count();
        int fila = (int) daAula.stream().filter(Reserva::naFila).count();
        return new AulaNaGrade(aula, Math.max(0, aula.getCapacidade() - confirmadas), fila);
    }
}
