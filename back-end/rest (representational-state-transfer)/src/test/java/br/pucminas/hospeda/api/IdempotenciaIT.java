package br.pucminas.hospeda.api;

import br.pucminas.hospeda.ClienteDaApi.Resposta;
import br.pucminas.hospeda.TesteDeIntegracao;
import org.junit.jupiter.api.Test;

import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** Section 9.4 and 17.5: the network of Viaje Minas goes down and the same booking is sent three times. */
class IdempotenciaIT extends TesteDeIntegracao {

    private static final String STANDARD_NO_FERIADO = pedidoDeReserva("STD", "2027-05-27", "2027-05-30");

    @Test
    void t06MesmaChaveTresVezesCriaUmaReserva() {
        String chave = UUID.randomUUID().toString();

        List<Resposta> respostas = IntStream.range(0, 3)
                .mapToObj(i -> viajeMinas.post("/v1/reservas", STANDARD_NO_FERIADO, "Idempotency-Key", chave))
                .toList();

        assertThat(respostas).extracting(Resposta::status).containsExactly(201, 201, 201);
        assertThat(respostas).extracting(Resposta::corpo).containsOnly(respostas.getFirst().corpo());
        assertThat(respostas).extracting(r -> r.cabecalho("Location")).containsOnly(
                respostas.getFirst().cabecalho("Location"));
        assertThat(respostas).extracting(r -> r.cabecalho("Idempotent-Replayed"))
                .containsExactly(null, "true", "true");
        assertThat(respostas.getFirst().json().path("total").decimalValue()).isEqualByComparingTo("1386.00");
        assertThat(jdbc.sql("SELECT count(*) FROM reserva").query(Integer.class).single()).isOne();
        assertThat(vendidos("STD", "2027-05-27")).isOne();
    }

    @Test
    void aOrdemDosCamposEOsEspacosNaoMudamACorpo() {
        String chave = UUID.randomUUID().toString();
        viajeMinas.post("/v1/reservas", STANDARD_NO_FERIADO, "Idempotency-Key", chave);

        String reordenado = """
                {"tipo":"STD","hotelId":"%s","adultos":2,"saida":"2027-05-30","chegada":"2027-05-27",
                 "hospede":{"chegadaPrevista":"15:00","telefone":"+55 31 99999-0000","email":"ana.prado@exemplo.com",
                 "nome":"Ana Prado"}}""".formatted(POUSADA);

        assertThat(viajeMinas.post("/v1/reservas", reordenado, "Idempotency-Key", chave)
                .cabecalho("Idempotent-Replayed")).isEqualTo("true");
    }

    @Test
    void t07MesmaChaveComOutroCorpo() {
        String chave = UUID.randomUUID().toString();
        viajeMinas.post("/v1/reservas", STANDARD_NO_FERIADO, "Idempotency-Key", chave);

        Resposta resposta = viajeMinas.post("/v1/reservas", pedidoDeReserva("SUP", "2027-05-27", "2027-05-30"),
                "Idempotency-Key", chave);

        assertThat(resposta.status()).isEqualTo(422);
        assertThat(resposta.tipoDoProblema()).isEqualTo("chave-reutilizada");
        assertThat(vendidos("SUP", "2027-05-27")).isEqualTo(2);
    }

    @Test
    void t08PostSemChave() {
        Resposta semChave = viajeMinas.post("/v1/reservas", STANDARD_NO_FERIADO);
        Resposta chaveInvalida = viajeMinas.post("/v1/reservas", STANDARD_NO_FERIADO, "Idempotency-Key", "123");

        assertThat(semChave.status()).isEqualTo(400);
        assertThat(semChave.json().path("detail").asText()).contains("Idempotency-Key");
        assertThat(chaveInvalida.status()).isEqualTo(400);
        assertThat(jdbc.sql("SELECT count(*) FROM reserva").query(Integer.class).single()).isZero();
    }

    @Test
    void doisParceirosPodemUsarOMesmoUuid() {
        String chave = UUID.randomUUID().toString();

        assertThat(viajeMinas.post("/v1/reservas", STANDARD_NO_FERIADO, "Idempotency-Key", chave).status())
                .isEqualTo(201);
        assertThat(reservaJa.post("/v1/reservas", STANDARD_NO_FERIADO, "Idempotency-Key", chave)
                .cabecalho("Idempotent-Replayed")).isNull();
        assertThat(jdbc.sql("SELECT count(*) FROM reserva").query(Integer.class).single()).isEqualTo(2);
    }

    @Test
    void umErroLiberaAChaveParaUmaNovaTentativa() {
        String chave = UUID.randomUUID().toString();
        jdbc.sql("UPDATE inventario SET vendas_fechadas = true WHERE tipo = 'STD' AND noite = '2027-05-28'").update();
        assertThat(viajeMinas.post("/v1/reservas", STANDARD_NO_FERIADO, "Idempotency-Key", chave).status())
                .isEqualTo(409);

        jdbc.sql("UPDATE inventario SET vendas_fechadas = false").update();

        Resposta novaTentativa = viajeMinas.post("/v1/reservas", STANDARD_NO_FERIADO, "Idempotency-Key", chave);
        assertThat(novaTentativa.status()).isEqualTo(201);
        assertThat(novaTentativa.cabecalho("Idempotent-Replayed")).isNull();
    }

    @Test
    void chaveAindaEmProcessamentoResponde409ComRetryAfter() {
        String chave = UUID.randomUUID().toString();
        String hash = "0".repeat(64);
        jdbc.sql("""
                        INSERT INTO chave_idempotencia (parceiro_id, chave, hash_requisicao, estado, iniciada_em,
                                                        expira_em)
                        VALUES ('viaje-minas', CAST(? AS uuid), ?, 'EM_PROCESSAMENTO', ?, ?)""")
                .params(chave, hash, Timestamp.from(em("2027-05-10T14:00")), Timestamp.from(em("2027-05-11T14:00")))
                .update();

        Resposta resposta = viajeMinas.post("/v1/reservas", STANDARD_NO_FERIADO, "Idempotency-Key", chave);

        // The stored hash is of another body, so the check of the body comes first: 422.
        assertThat(resposta.status()).isEqualTo(422);
        jdbc.sql("DELETE FROM chave_idempotencia").update();

        viajeMinas.post("/v1/reservas", STANDARD_NO_FERIADO, "Idempotency-Key", chave);
        jdbc.sql("UPDATE chave_idempotencia SET estado = 'EM_PROCESSAMENTO'").update();
        Resposta emAndamento = viajeMinas.post("/v1/reservas", STANDARD_NO_FERIADO, "Idempotency-Key", chave);
        assertThat(emAndamento.status()).isEqualTo(409);
        assertThat(emAndamento.tipoDoProblema()).isEqualTo("requisicao-em-andamento");
        assertThat(emAndamento.cabecalho("Retry-After")).isEqualTo("1");
    }

    @Test
    void depoisDe24HorasAChaveVale() {
        String chave = UUID.randomUUID().toString();
        viajeMinas.post("/v1/reservas", pedidoDeReserva("STD", "2027-06-01", "2027-06-03"), "Idempotency-Key", chave);

        irPara("2027-05-11T14:01");
        Resposta depois = viajeMinas.post("/v1/reservas", pedidoDeReserva("STD", "2027-06-01", "2027-06-03"),
                "Idempotency-Key", chave);

        assertThat(depois.status()).isEqualTo(201);
        assertThat(depois.cabecalho("Idempotent-Replayed")).isNull();
        assertThat(jdbc.sql("SELECT count(*) FROM reserva").query(Integer.class).single()).isEqualTo(2);
    }

    @Test
    void cancelamentoTambemEIdempotente() {
        String codigo = reservar(viajeMinas, "STD", "2027-06-01", "2027-06-03");
        String chave = UUID.randomUUID().toString();

        Resposta primeira = viajeMinas.post("/v1/reservas/" + codigo + "/cancelamento", "{\"motivo\": \"desistiu\"}",
                "Idempotency-Key", chave);
        Resposta segunda = viajeMinas.post("/v1/reservas/" + codigo + "/cancelamento", "{\"motivo\": \"desistiu\"}",
                "Idempotency-Key", chave);

        assertThat(primeira.status()).isEqualTo(201);
        assertThat(segunda.status()).isEqualTo(201);
        assertThat(segunda.corpo()).isEqualTo(primeira.corpo());
        assertThat(vendidos("STD", "2027-06-01")).isZero();
    }
}
