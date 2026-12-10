package br.pucminas.plateia.unidade.reserva;

import br.pucminas.plateia.modelo.ContadorSetor;
import br.pucminas.plateia.modelo.CotaShow;
import br.pucminas.plateia.modelo.Entidade;
import br.pucminas.plateia.modelo.EstadoLugar;
import br.pucminas.plateia.modelo.EstadoReserva;
import br.pucminas.plateia.modelo.NomesGrade;
import br.pucminas.plateia.modelo.Reserva;
import br.pucminas.plateia.unidade.apoio.Cenario;
import br.pucminas.plateia.unidade.apoio.ClusterDeTeste;
import br.pucminas.plateia.unidade.apoio.Cpfs;
import br.pucminas.plateia.unidade.apoio.Unidade;
import br.pucminas.plateia.unidade.erro.ErroNegocio;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static br.pucminas.plateia.modelo.TipoIngresso.INTEIRA;
import static br.pucminas.plateia.modelo.TipoIngresso.MEIA;
import static br.pucminas.plateia.unidade.apoio.Cenario.item;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ReservaTest {

    private ClusterDeTeste cluster;

    @BeforeAll
    void iniciar() {
        cluster = ClusterDeTeste.iniciar(3);
    }

    @AfterAll
    void parar() {
        cluster.close();
    }

    private static String novoId() {
        return "R-" + UUID.randomUUID();
    }

    @Test
    void reservaDaAnaComMeiaEInteiraCalculaOTotalEPrendeOsLugares() {
        Cenario cenario = Cenario.aberto(cluster);
        Unidade unidade = cluster.unidade(1);

        Reserva reserva = unidade.reservas.reservarItens(novoId(), cenario.showId, cenario.pedido(cenario.cadeiraInferior,
                item(cenario.lugarCi("C-12", 18), MEIA, Cpfs.numero(1)),
                item(cenario.lugarCi("C-12", 17), INTEIRA, Cpfs.numero(2))));

        assertThat(reserva.total()).isEqualByComparingTo("858.00");
        assertThat(reserva.expiraEm()).isEqualTo(cluster.relogio.instant().plus(Duration.ofMinutes(10)));
        assertThat(unidade.grade.lugares().get(cenario.lugarCi("C-12", 18)).estado()).isEqualTo(EstadoLugar.RESERVADO);
        assertThat(unidade.grade.contadores().get(cenario.cadeiraInferior).reservados()).isEqualTo(2);
        assertThat(unidade.grade.cotas().get(cenario.showId).meiasUsadas()).isEqualTo(1);
        assertThat(reserva.itens()).allSatisfy(item -> {
            assertThat(item.hashCpf()).hasSize(64).doesNotContain(Cpfs.numero(1));
            assertThat(item.cpfCifrado()).doesNotContain(Cpfs.numero(1));
        });
        assertThat(cluster.bomba.assincronas()).anyMatch(m -> m.entidade() == Entidade.RESERVA
                && m.id().equals(reserva.reservaId()));
    }

    @Test
    void brunoPerdeADisputaERecebeSugestoesDaMesmaFila() {
        Cenario cenario = Cenario.aberto(cluster);
        cluster.unidade(0).reservas.reservarItens(novoId(), cenario.showId, cenario.pedido(cenario.cadeiraInferior,
                item(cenario.lugarCi("C-12", 18), MEIA, Cpfs.numero(1)),
                item(cenario.lugarCi("C-12", 17), INTEIRA, Cpfs.numero(2))));

        assertThatThrownBy(() -> cluster.unidade(2).reservas.reservarItens(novoId(), cenario.showId,
                cenario.pedido(cenario.cadeiraInferior, item(cenario.lugarCi("C-12", 18), INTEIRA, Cpfs.numero(3)))))
                .isInstanceOfSatisfying(ErroNegocio.class, erro -> {
                    assertThat(erro.status().value()).isEqualTo(409);
                    assertThat(erro.extras().get("sugestoes"))
                            .isEqualTo(List.of(cenario.lugarCi("C-12", 19), cenario.lugarCi("C-12", 20)));
                });
    }

    @Test
    void t03_cincoIngressosNumaReserva() {
        Cenario cenario = Cenario.aberto(cluster);
        var itens = java.util.stream.IntStream.rangeClosed(1, 5)
                .mapToObj(n -> item(cenario.lugarCi("C-1", n), INTEIRA, Cpfs.numero(n)))
                .toArray(br.pucminas.plateia.unidade.reserva.PedidoReserva.Item[]::new);

        assertThatThrownBy(() -> cluster.unidade(0).reservas.reservarItens(novoId(), cenario.showId,
                cenario.pedido(cenario.cadeiraInferior, itens)))
                .isInstanceOfSatisfying(ErroNegocio.class, erro -> assertThat(erro.status().value()).isEqualTo(422));
    }

    @Test
    void t04_cpfComTresIngressosTentaReservarMaisDois() {
        Cenario cenario = Cenario.aberto(cluster);
        String cpf = Cpfs.numero(40);
        cluster.unidade(0).reservas.reservarItens(novoId(), cenario.showId, cenario.pedido(cenario.pista,
                item(null, INTEIRA, cpf), item(null, INTEIRA, cpf), item(null, INTEIRA, cpf)));

        assertThatThrownBy(() -> cluster.unidade(1).reservas.reservarItens(novoId(), cenario.showId,
                cenario.pedido(cenario.pista, item(null, INTEIRA, cpf), item(null, INTEIRA, cpf))))
                .isInstanceOfSatisfying(ErroNegocio.class, erro -> assertThat(erro.status().value()).isEqualTo(422));
        assertThat(cluster.unidade(2).grade.contadores().get(cenario.pista).reservados()).isEqualTo(3);
    }

    @Test
    void t07_reservaVenceEAVarreduraDevolveLugarContadoresECotas() {
        Cenario cenario = Cenario.aberto(cluster);
        String lugar = cenario.lugarCi("C-3", 5);
        Reserva reserva = cluster.unidade(0).reservas.reservarItens(novoId(), cenario.showId,
                cenario.pedido(cenario.cadeiraInferior, item(lugar, MEIA, Cpfs.numero(70))));

        cluster.relogio.avancar(Duration.ofMinutes(10));
        cluster.unidades.forEach(unidade -> unidade.reservas.expirarVencidasLocais());

        Unidade unidade = cluster.unidade(1);
        assertThat(unidade.grade.reservas().get(reserva.reservaId()).estado()).isEqualTo(EstadoReserva.EXPIRADA);
        assertThat(unidade.grade.lugares().get(lugar).estado()).isEqualTo(EstadoLugar.DISPONIVEL);
        assertThat(unidade.grade.contadores().get(cenario.cadeiraInferior))
                .isEqualTo(new ContadorSetor(cenario.cadeiraInferior, 600, 0, 0));
        assertThat(unidade.grade.cotas().get(cenario.showId).meiasUsadas()).isZero();
        String hash = unidade.hasher.hash(Cpfs.numero(70));
        assertThat(unidade.grade.cotasCpf().get(NomesGrade.chaveCotaCpf(cenario.showId, hash))).isNull();
    }

    @Test
    void carlosReservaQuatroDePistaEAsVagasVoltamQuandoExpira() {
        Cenario cenario = Cenario.aberto(cluster);
        String carlos = Cpfs.numero(80);
        Reserva reserva = cluster.unidade(2).reservas.reservarItens(novoId(), cenario.showId,
                cenario.pedido(cenario.pista, item(null, INTEIRA, carlos), item(null, INTEIRA, carlos),
                        item(null, INTEIRA, carlos), item(null, INTEIRA, carlos)));
        assertThat(reserva.total()).isEqualByComparingTo("1672.00");

        cluster.relogio.avancar(Duration.ofMinutes(10).plusSeconds(1));
        cluster.unidades.forEach(unidade -> unidade.reservas.expirarVencidasLocais());

        assertThat(cluster.unidade(0).grade.contadores().get(cenario.pista).disponiveis()).isEqualTo(1_000);
    }

    @Test
    void t10_mesmaIdempotencyKeyDuasVezesFazUmaReserva() {
        Cenario cenario = Cenario.aberto(cluster);
        String cpf = Cpfs.numero(100);
        String token = cenario.admitir(0, cpf, "celular-100");
        var pedido = cenario.pedido(cenario.pista, item(null, INTEIRA, cpf));

        ServicoReserva.Resultado primeira = cluster.unidade(0).reservas.reservar(pedido, "chave-100", token, "celular-100");
        ServicoReserva.Resultado segunda = cluster.unidade(2).reservas.reservar(pedido, "chave-100", token, "celular-100");

        assertThat(primeira.criada()).isTrue();
        assertThat(segunda.criada()).isFalse();
        assertThat(segunda.reserva().reservaId()).isEqualTo(primeira.reserva().reservaId());
        assertThat(cluster.unidade(1).grade.contadores().get(cenario.pista).reservados()).isEqualTo(1);
    }

    @Test
    void t11_terceiroLugarOcupadoDevolveOsDoisPrimeiros() {
        Cenario cenario = Cenario.aberto(cluster);
        cluster.unidade(0).reservas.reservarItens(novoId(), cenario.showId, cenario.pedido(cenario.cadeiraInferior,
                item(cenario.lugarCi("C-7", 3), INTEIRA, Cpfs.numero(110))));

        assertThatThrownBy(() -> cluster.unidade(1).reservas.reservarItens(novoId(), cenario.showId,
                cenario.pedido(cenario.cadeiraInferior,
                        item(cenario.lugarCi("C-7", 1), MEIA, Cpfs.numero(111)),
                        item(cenario.lugarCi("C-7", 2), INTEIRA, Cpfs.numero(111)),
                        item(cenario.lugarCi("C-7", 3), INTEIRA, Cpfs.numero(111)))))
                .isInstanceOf(ErroNegocio.class);

        Unidade unidade = cluster.unidade(2);
        assertThat(unidade.grade.lugares().get(cenario.lugarCi("C-7", 1)).estado()).isEqualTo(EstadoLugar.DISPONIVEL);
        assertThat(unidade.grade.lugares().get(cenario.lugarCi("C-7", 2)).estado()).isEqualTo(EstadoLugar.DISPONIVEL);
        assertThat(unidade.grade.cotas().get(cenario.showId).meiasUsadas()).isZero();
        assertThat(unidade.grade.cotasCpf().get(NomesGrade.chaveCotaCpf(cenario.showId,
                unidade.hasher.hash(Cpfs.numero(111))))).isNull();
        assertThat(unidade.grade.contadores().get(cenario.cadeiraInferior).reservados()).isEqualTo(1);
    }

    @Test
    void t14_reservaSemTokenDeAdmissao() {
        Cenario cenario = Cenario.aberto(cluster);

        assertThatThrownBy(() -> cluster.unidade(0).reservas.reservar(
                cenario.pedido(cenario.pista, item(null, INTEIRA, Cpfs.numero(140))), "chave-140", null, null))
                .isInstanceOfSatisfying(ErroNegocio.class, erro -> assertThat(erro.status().value()).isEqualTo(403));
        assertThatThrownBy(() -> cluster.unidade(0).reservas.reservar(
                cenario.pedido(cenario.pista, item(null, INTEIRA, Cpfs.numero(140))), "chave-141", "falso.token", null))
                .isInstanceOfSatisfying(ErroNegocio.class, erro -> assertThat(erro.status().value()).isEqualTo(403));
    }

    @Test
    void umaAdmissaoValeUmaReserva() {
        Cenario cenario = Cenario.aberto(cluster);
        String cpf = Cpfs.numero(150);
        String token = cenario.admitir(1, cpf, null);
        cluster.unidade(1).reservas.reservar(cenario.pedido(cenario.pista, item(null, INTEIRA, cpf)),
                "chave-150", token, null);

        assertThatThrownBy(() -> cluster.unidade(2).reservas.reservar(
                cenario.pedido(cenario.pista, item(null, INTEIRA, cpf)), "chave-151", token, null))
                .isInstanceOfSatisfying(ErroNegocio.class, erro -> assertThat(erro.status().value()).isEqualTo(403));
    }

    @Test
    void reservaQueFalhaDevolveAAdmissaoParaTentarOutroLugar() {
        Cenario cenario = Cenario.aberto(cluster);
        cluster.unidade(0).reservas.reservarItens(novoId(), cenario.showId, cenario.pedido(cenario.cadeiraInferior,
                item(cenario.lugarCi("C-9", 9), INTEIRA, Cpfs.numero(160))));
        String cpf = Cpfs.numero(161);
        String token = cenario.admitir(0, cpf, null);

        assertThatThrownBy(() -> cluster.unidade(0).reservas.reservar(cenario.pedido(cenario.cadeiraInferior,
                item(cenario.lugarCi("C-9", 9), INTEIRA, cpf)), "chave-161", token, null))
                .isInstanceOf(ErroNegocio.class);
        ServicoReserva.Resultado outra = cluster.unidade(1).reservas.reservar(cenario.pedido(cenario.cadeiraInferior,
                item(cenario.lugarCi("C-9", 10), INTEIRA, cpf)), "chave-162", token, null);

        assertThat(outra.criada()).isTrue();
    }

    @Test
    void cotaDeMeiaEsgotadaRecusaSoQuemPedeMeia() {
        Cenario cenario = Cenario.aberto(cluster);
        cluster.unidade(0).grade.cotas().set(cenario.showId, new CotaShow(cenario.showId, 720, 720));

        assertThatThrownBy(() -> cluster.unidade(1).reservas.reservarItens(novoId(), cenario.showId,
                cenario.pedido(cenario.pista, item(null, MEIA, Cpfs.numero(170)))))
                .isInstanceOfSatisfying(ErroNegocio.class, erro -> {
                    assertThat(erro.status().value()).isEqualTo(409);
                    assertThat(erro.titulo()).isEqualTo("Meia-entrada esgotada");
                });
        assertThat(cluster.unidade(1).reservas.reservarItens(novoId(), cenario.showId,
                cenario.pedido(cenario.pista, item(null, INTEIRA, Cpfs.numero(170))))).isNotNull();
    }

    @Test
    void pistaEsgotada() {
        Cenario cenario = Cenario.comPista(cluster, 2);
        cluster.unidade(0).reservas.reservarItens(novoId(), cenario.showId, cenario.pedido(cenario.pista,
                item(null, INTEIRA, Cpfs.numero(180)), item(null, INTEIRA, Cpfs.numero(181))));

        assertThatThrownBy(() -> cluster.unidade(1).reservas.reservarItens(novoId(), cenario.showId,
                cenario.pedido(cenario.pista, item(null, INTEIRA, Cpfs.numero(182)))))
                .isInstanceOfSatisfying(ErroNegocio.class, erro -> assertThat(erro.titulo()).isEqualTo("Setor esgotado"));
        assertThat(cluster.unidade(2).grade.cotasCpf().get(NomesGrade.chaveCotaCpf(cenario.showId,
                cluster.unidade(2).hasher.hash(Cpfs.numero(182))))).isNull();
    }

    @Test
    void cpfInvalidoELugarDeOutroSetorSaoRecusados() {
        Cenario cenario = Cenario.aberto(cluster);

        assertThatThrownBy(() -> cluster.unidade(0).reservas.reservarItens(novoId(), cenario.showId,
                cenario.pedido(cenario.pista, item(null, INTEIRA, "123.456.789-00"))))
                .isInstanceOfSatisfying(ErroNegocio.class, erro -> assertThat(erro.status().value()).isEqualTo(422));
        assertThatThrownBy(() -> cluster.unidade(0).reservas.reservarItens(novoId(), cenario.showId,
                cenario.pedido(cenario.cadeiraSuperior, item(cenario.lugarCi("C-1", 1), INTEIRA, Cpfs.numero(190)))))
                .isInstanceOfSatisfying(ErroNegocio.class, erro -> assertThat(erro.status().value()).isEqualTo(422));
    }
}
