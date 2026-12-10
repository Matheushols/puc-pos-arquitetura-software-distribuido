package br.pucminas.plateia.unidade.config;

import br.pucminas.plateia.unidade.bomba.PublicadorKafka;
import br.pucminas.plateia.unidade.bomba.PublicadorMudancas;
import br.pucminas.plateia.unidade.fila.AdmissaoAgendada;
import br.pucminas.plateia.unidade.fila.ServicoFila;
import br.pucminas.plateia.unidade.fila.TokenAdmissao;
import br.pucminas.plateia.unidade.grade.ConfiguracaoGrade;
import br.pucminas.plateia.unidade.grade.Grade;
import br.pucminas.plateia.unidade.pagamento.ServicoPagamento;
import br.pucminas.plateia.unidade.portaria.AssinadorQr;
import br.pucminas.plateia.unidade.portaria.ServicoPortaria;
import br.pucminas.plateia.unidade.privacidade.CifradorCpf;
import br.pucminas.plateia.unidade.privacidade.HasherCpf;
import br.pucminas.plateia.unidade.reserva.ExpiracaoAgendada;
import br.pucminas.plateia.unidade.reserva.ServicoReserva;
import br.pucminas.plateia.unidade.show.ServicoShow;
import com.hazelcast.core.Hazelcast;
import com.hazelcast.core.HazelcastInstance;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Clock;

/**
 * Wires the unit by hand. The services are plain classes, so the grid tests build the very same objects on top of a
 * three member cluster started inside the test process.
 */
@Configuration
public class ConfiguracaoUnidade {

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }

    @Bean(destroyMethod = "shutdown")
    HazelcastInstance hazelcast(PropriedadesUnidade propriedades) {
        return Hazelcast.newHazelcastInstance(ConfiguracaoGrade.criar(propriedades.hazelcast().paraGrade()));
    }

    @Bean
    Grade grade(HazelcastInstance hazelcast) {
        return new Grade(hazelcast);
    }

    @Bean
    HasherCpf hasherCpf(PropriedadesUnidade propriedades) {
        return new HasherCpf(propriedades.segredos().hashCpf());
    }

    @Bean
    CifradorCpf cifradorCpf(PropriedadesUnidade propriedades) {
        return new CifradorCpf(propriedades.segredos().cifraCpf());
    }

    @Bean
    TokenAdmissao tokenAdmissao(PropriedadesUnidade propriedades) {
        return new TokenAdmissao(propriedades.segredos().admissao());
    }

    @Bean
    AssinadorQr assinadorQr(PropriedadesUnidade propriedades) {
        return new AssinadorQr(propriedades.segredos().qr());
    }

    @Bean
    PublicadorKafka publicadorMudancas(KafkaTemplate<String, String> kafka, PropriedadesUnidade propriedades) {
        return new PublicadorKafka(kafka, propriedades.bomba().limitePendentes());
    }

    @Bean
    ServicoShow servicoShow(Grade grade, PublicadorMudancas bomba, Clock relogio) {
        return new ServicoShow(grade, bomba, relogio);
    }

    @Bean
    ServicoFila servicoFila(Grade grade, HasherCpf hasher, TokenAdmissao tokens, Clock relogio,
                            PropriedadesUnidade propriedades) {
        return new ServicoFila(grade, hasher, tokens, relogio, propriedades.fila().janela(),
                propriedades.fila().ritmoPorMinuto());
    }

    @Bean
    ServicoReserva servicoReserva(Grade grade, ServicoFila fila, PublicadorMudancas bomba, HasherCpf hasher,
                                  CifradorCpf cifrador, Clock relogio, PropriedadesUnidade propriedades) {
        return new ServicoReserva(grade, fila, bomba, hasher, cifrador, relogio, propriedades.reserva().duracao());
    }

    @Bean
    ServicoPagamento servicoPagamento(Grade grade, ServicoReserva reservas, PublicadorMudancas bomba,
                                      AssinadorQr assinador, Clock relogio, PropriedadesUnidade propriedades) {
        return new ServicoPagamento(grade, reservas, bomba, assinador, propriedades.segredos().webhook(), relogio);
    }

    @Bean
    ServicoPortaria servicoPortaria(Grade grade, AssinadorQr assinador, CifradorCpf cifrador,
                                    PublicadorMudancas bomba, Clock relogio) {
        return new ServicoPortaria(grade, assinador, cifrador, bomba, relogio);
    }

    @Bean
    AdmissaoAgendada admissaoAgendada(Grade grade, ServicoFila fila) {
        return new AdmissaoAgendada(grade, fila);
    }

    @Bean
    ExpiracaoAgendada expiracaoAgendada(Grade grade, ServicoReserva reservas) {
        return new ExpiracaoAgendada(grade, reservas);
    }
}
