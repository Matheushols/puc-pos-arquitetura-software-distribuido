package br.pucminas.hospeda.plataforma;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

/** Everything the API reads from {@code hospeda.*}. */
@ConfigurationProperties("hospeda")
public record PropriedadesHospeda(
        @DefaultValue("America/Sao_Paulo") ZoneId fuso,
        String chaveCifraDados,
        @DefaultValue Relogio relogio,
        @DefaultValue Api api,
        @DefaultValue Idempotencia idempotencia,
        @DefaultValue Disponibilidade disponibilidade,
        @DefaultValue Webhooks webhooks,
        @DefaultValue Lgpd lgpd) {

    public record Relogio(String inicio, @DefaultValue("false") boolean ajustavel) {
    }

    /**
     * @param problemas base of the problem types, one page per error in the portal (section 18)
     * @param versoes   lifecycle of each API version (section 9.6): deprecation and sunset dates
     */
    public record Api(@DefaultValue("https://api.hospeda.exemplo/problemas/") String problemas,
                      @DefaultValue("false") boolean manutencao,
                      @DefaultValue("20") int limitePadrao,
                      @DefaultValue("100") int limiteMaximo,
                      Map<String, Versao> versoes) {

        public Versao versao(String nome) {
            return versoes == null ? null : versoes.get(nome);
        }
    }

    public record Versao(OffsetDateTime deprecacao, OffsetDateTime sunset, String sucessora) {
    }

    public record Idempotencia(@DefaultValue("24h") Duration validade,
                               @DefaultValue("1m") Duration abandono) {
    }

    public record Disponibilidade(@DefaultValue("30") int maximoNoites,
                                  @DefaultValue("30") int cacheSegundos) {
    }

    /**
     * @param hostsLiberados the only internal names a webhook may point to (section 21.2); empty in production
     * @param esperas        wait before each new attempt (section 12); after the last one, the delivery is dropped
     */
    public record Webhooks(@DefaultValue("1s") Duration intervalo,
                           @DefaultValue("20") int lote,
                           List<String> hostsLiberados,
                           @DefaultValue({"1m", "5m", "30m", "2h", "12h", "24h"}) List<Duration> esperas,
                           @DefaultValue("10") int falhasParaAbrirDisjuntor,
                           @DefaultValue("10m") Duration pausaDoDisjuntor,
                           @DefaultValue("5m") Duration toleranciaAssinatura,
                           @DefaultValue("avisos@hospeda.exemplo") String emailRemetente) {

        public List<String> hostsLiberadosOuVazio() {
            return hostsLiberados == null ? List.of() : hostsLiberados;
        }
    }

    /** Guest data is erased this long after check-out (section 19). */
    public record Lgpd(@DefaultValue("730d") Duration retencao) {
    }
}
