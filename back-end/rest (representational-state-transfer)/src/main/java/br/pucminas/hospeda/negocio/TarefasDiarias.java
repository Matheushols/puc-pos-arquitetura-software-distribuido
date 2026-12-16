package br.pucminas.hospeda.negocio;

import br.pucminas.hospeda.persistencia.ChaveIdempotenciaRepository;
import br.pucminas.hospeda.persistencia.ReservaRepository;
import br.pucminas.hospeda.plataforma.PropriedadesHospeda;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

/** The jobs of the day: no-shows (RN06) and erasing old guest data (section 19, LGPD). */
@Service
public class TarefasDiarias {

    private final ServicoReserva reservas;
    private final ReservaRepository repositorio;
    private final ChaveIdempotenciaRepository chaves;
    private final Clock relogio;
    private final Duration retencao;

    TarefasDiarias(ServicoReserva reservas, ReservaRepository repositorio, ChaveIdempotenciaRepository chaves,
                   Clock relogio, PropriedadesHospeda propriedades) {
        this.reservas = reservas;
        this.repositorio = repositorio;
        this.chaves = chaves;
        this.relogio = relogio;
        this.retencao = propriedades.lgpd().retencao();
    }

    public List<String> marcarNoShows() {
        return reservas.marcarNoShows(LocalDate.now(relogio));
    }

    @Transactional
    public int apagarDadosPessoaisAntigos() {
        LocalDate limite = LocalDate.now(relogio).minusDays(retencao.toDays());
        return repositorio.apagarDadosPessoaisAte(limite, relogio.instant());
    }

    /** Section 9.4: an Idempotency-Key is valid for 24 hours. */
    public int apagarChavesExpiradas() {
        return chaves.apagarExpiradas(relogio.instant());
    }
}
