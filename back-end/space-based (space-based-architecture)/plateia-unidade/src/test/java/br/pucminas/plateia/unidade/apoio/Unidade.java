package br.pucminas.plateia.unidade.apoio;

import br.pucminas.plateia.unidade.bomba.PublicadorMudancas;
import br.pucminas.plateia.unidade.fila.ServicoFila;
import br.pucminas.plateia.unidade.fila.TokenAdmissao;
import br.pucminas.plateia.unidade.grade.Grade;
import br.pucminas.plateia.unidade.pagamento.ServicoPagamento;
import br.pucminas.plateia.unidade.portaria.AssinadorQr;
import br.pucminas.plateia.unidade.portaria.ServicoPortaria;
import br.pucminas.plateia.unidade.privacidade.CifradorCpf;
import br.pucminas.plateia.unidade.privacidade.HasherCpf;
import br.pucminas.plateia.unidade.reserva.ServicoReserva;
import br.pucminas.plateia.unidade.show.ServicoShow;
import com.hazelcast.core.HazelcastInstance;

import java.time.Clock;
import java.time.Duration;

/** One processing unit of the test cluster: the same services ConfiguracaoUnidade wires, on one member. */
public final class Unidade {

    public static final String SEGREDO_WEBHOOK = "segredo-webhook-teste";

    public final HazelcastInstance hazelcast;
    public final Grade grade;
    public final ServicoShow shows;
    public final ServicoFila fila;
    public final ServicoReserva reservas;
    public final ServicoPagamento pagamentos;
    public final ServicoPortaria portaria;
    public final HasherCpf hasher = new HasherCpf("segredo-hash-teste");
    public final AssinadorQr assinador = new AssinadorQr("segredo-qr-teste");
    public final CifradorCpf cifrador = new CifradorCpf("segredo-cifra-teste");
    public final TokenAdmissao tokens = new TokenAdmissao("segredo-admissao-teste");

    Unidade(HazelcastInstance hazelcast, PublicadorMudancas bomba, Clock relogio) {
        this.hazelcast = hazelcast;
        this.grade = new Grade(hazelcast);
        this.shows = new ServicoShow(grade, bomba, relogio);
        this.fila = new ServicoFila(grade, hasher, tokens, relogio, Duration.ofMinutes(5), 6_000);
        this.reservas = new ServicoReserva(grade, fila, bomba, hasher, cifrador, relogio, Duration.ofMinutes(10));
        this.pagamentos = new ServicoPagamento(grade, reservas, bomba, assinador, SEGREDO_WEBHOOK, relogio);
        this.portaria = new ServicoPortaria(grade, assinador, cifrador, bomba, relogio);
    }
}
