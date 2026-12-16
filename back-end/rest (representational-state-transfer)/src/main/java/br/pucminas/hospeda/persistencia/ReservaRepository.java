package br.pucminas.hospeda.persistencia;

import br.pucminas.hospeda.dominio.Cancelamento;
import br.pucminas.hospeda.dominio.DiariaReservada;
import br.pucminas.hospeda.dominio.Estadia;
import br.pucminas.hospeda.dominio.Hospede;
import br.pucminas.hospeda.dominio.Preco;
import br.pucminas.hospeda.dominio.Reserva;
import br.pucminas.hospeda.dominio.StatusReserva;
import br.pucminas.hospeda.plataforma.cifra.Cifrador;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Bookings with their nights and cancellation. The guest's data is encrypted here and nowhere else. */
@Repository
public class ReservaRepository {

    private final JdbcClient jdbc;
    private final Cifrador cifrador;

    ReservaRepository(JdbcClient jdbc, Cifrador cifrador) {
        this.jdbc = jdbc;
        this.cifrador = cifrador;
    }

    public boolean existe(String codigo) {
        return jdbc.sql("SELECT count(*) FROM reserva WHERE codigo = ?").param(codigo).query(Integer.class)
                .single() > 0;
    }

    public void inserir(Reserva reserva) {
        Hospede h = reserva.hospede();
        jdbc.sql("""
                        INSERT INTO reserva (codigo, parceiro_id, hotel_id, tipo, chegada, saida, adultos,
                               hospede_nome_cifrado, hospede_email_cifrado, hospede_telefone_cifrado,
                               observacoes_cifrado, chegada_prevista, subtotal, taxa_servico, total, status,
                               versao, criada_em)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(reserva.codigo(), reserva.parceiroId(), reserva.hotelId(), reserva.tipo(),
                        reserva.estadia().chegada(), reserva.estadia().saida(), reserva.adultos(),
                        cifrador.cifrar(h.nome()), cifrador.cifrar(h.email()), cifrador.cifrar(h.telefone()),
                        cifrador.cifrar(h.observacoes()), h.chegadaPrevista(), reserva.preco().subtotal(),
                        reserva.preco().taxaServico(), reserva.preco().total(), reserva.status().name(),
                        reserva.versao(), Timestamp.from(reserva.criadaEm()))
                .update();
        for (DiariaReservada diaria : reserva.diarias()) {
            jdbc.sql("INSERT INTO diaria_reservada (reserva_codigo, noite, tarifa) VALUES (?, ?, ?)")
                    .params(reserva.codigo(), diaria.noite(), diaria.tarifa())
                    .update();
        }
    }

    /**
     * Saves the mutable part of the booking, only if it is still at {@code versaoAnterior} (optimistic lock).
     * Returns false when somebody else changed it in between.
     */
    public boolean atualizar(Reserva reserva, long versaoAnterior) {
        Hospede h = reserva.hospede();
        int linhas = jdbc.sql("""
                        UPDATE reserva
                           SET hospede_nome_cifrado = ?, hospede_email_cifrado = ?, hospede_telefone_cifrado = ?,
                               observacoes_cifrado = ?, chegada_prevista = ?, status = ?, multa_no_show = ?,
                               versao = ?
                         WHERE codigo = ? AND versao = ?""")
                .params(cifrador.cifrar(h.nome()), cifrador.cifrar(h.email()), cifrador.cifrar(h.telefone()),
                        cifrador.cifrar(h.observacoes()), h.chegadaPrevista(), reserva.status().name(),
                        reserva.multaNoShow(), reserva.versao(), reserva.codigo(), versaoAnterior)
                .update();
        if (linhas == 1 && reserva.cancelamento() != null) {
            Cancelamento c = reserva.cancelamento();
            jdbc.sql("""
                            INSERT INTO cancelamento (reserva_codigo, em, multa, motivo, solicitante)
                            VALUES (?, ?, ?, ?, ?) ON CONFLICT DO NOTHING""")
                    .params(reserva.codigo(), Timestamp.from(c.em()), c.multa(), c.motivo(), c.solicitante())
                    .update();
        }
        return linhas == 1;
    }

    public Optional<Reserva> buscar(String codigo) {
        return carregar("WHERE r.codigo = :valor", codigo, null, 1).stream().findFirst();
    }

    /** RN08: the partner's own bookings, a page after the code {@code depoisDe}. */
    public List<Reserva> doParceiro(String parceiroId, String depoisDe, int limite) {
        return carregar("WHERE r.parceiro_id = :valor", parceiroId, depoisDe, limite);
    }

    public List<Reserva> doHotel(String hotelId, String depoisDe, int limite) {
        return carregar("WHERE r.hotel_id = :valor", hotelId, depoisDe, limite);
    }

    /** RN06: confirmed bookings whose arrival day is over (the day after arrival, without check-in). */
    public List<String> confirmadasComChegadaAntesDe(LocalDate dia) {
        return jdbc.sql("SELECT codigo FROM reserva WHERE status = 'CONFIRMADA' AND chegada < ? ORDER BY codigo")
                .param(dia).query(String.class).list();
    }

    /** Section 19, LGPD: erases the guest's data of finished stays that left before {@code limite}. */
    public int apagarDadosPessoaisAte(LocalDate limite, Instant agora) {
        return jdbc.sql("""
                        UPDATE reserva
                           SET hospede_nome_cifrado = NULL, hospede_email_cifrado = NULL,
                               hospede_telefone_cifrado = NULL, observacoes_cifrado = NULL,
                               dados_apagados_em = ?
                         WHERE saida < ? AND dados_apagados_em IS NULL
                           AND status IN ('ENCERRADA', 'CANCELADA', 'NO_SHOW')""")
                .params(Timestamp.from(agora), limite)
                .update();
    }

    private List<Reserva> carregar(String filtro, String valor, String depoisDe, int limite) {
        List<Linha> linhas = jdbc.sql("""
                        SELECT r.*, c.em AS c_em, c.multa AS c_multa, c.motivo AS c_motivo,
                               c.solicitante AS c_solicitante
                          FROM reserva r LEFT JOIN cancelamento c ON c.reserva_codigo = r.codigo
                        """ + filtro + """
                           AND (CAST(:depoisDe AS varchar) IS NULL OR r.codigo > :depoisDe)
                         ORDER BY r.codigo
                         LIMIT :limite""")
                .param("valor", valor)
                .param("depoisDe", depoisDe)
                .param("limite", limite)
                .query((rs, n) -> linha(rs)).list();
        if (linhas.isEmpty()) {
            return List.of();
        }
        Map<String, List<DiariaReservada>> diarias = diarias(linhas.stream().map(Linha::codigo).toList());
        List<Reserva> reservas = new ArrayList<>();
        for (Linha linha : linhas) {
            reservas.add(linha.reserva(diarias.getOrDefault(linha.codigo(), List.of())));
        }
        return reservas;
    }

    private Map<String, List<DiariaReservada>> diarias(List<String> codigos) {
        return jdbc.sql("""
                        SELECT reserva_codigo, noite, tarifa FROM diaria_reservada
                         WHERE reserva_codigo IN (:codigos) ORDER BY reserva_codigo, noite""")
                .param("codigos", codigos)
                .query((rs, n) -> Map.entry(rs.getString("reserva_codigo"),
                        new DiariaReservada(rs.getObject("noite", LocalDate.class), rs.getBigDecimal("tarifa"))))
                .list().stream()
                .collect(Collectors.groupingBy(Map.Entry::getKey,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
    }

    private Linha linha(ResultSet rs) throws SQLException {
        Hospede hospede = new Hospede(cifrador.decifrar(rs.getString("hospede_nome_cifrado")),
                cifrador.decifrar(rs.getString("hospede_email_cifrado")),
                cifrador.decifrar(rs.getString("hospede_telefone_cifrado")),
                rs.getObject("chegada_prevista", LocalTime.class),
                cifrador.decifrar(rs.getString("observacoes_cifrado")));
        Timestamp canceladaEm = rs.getTimestamp("c_em");
        Cancelamento cancelamento = canceladaEm == null ? null : new Cancelamento(canceladaEm.toInstant(),
                rs.getBigDecimal("c_multa"), rs.getString("c_motivo"), rs.getString("c_solicitante"));
        return new Linha(rs.getString("codigo").trim(), rs.getString("parceiro_id"), rs.getString("hotel_id"),
                rs.getString("tipo"),
                new Estadia(rs.getObject("chegada", LocalDate.class), rs.getObject("saida", LocalDate.class)),
                rs.getInt("adultos"), hospede, rs.getBigDecimal("subtotal"), rs.getBigDecimal("taxa_servico"),
                rs.getBigDecimal("total"), StatusReserva.valueOf(rs.getString("status")), rs.getLong("versao"),
                rs.getTimestamp("criada_em").toInstant(), cancelamento, rs.getBigDecimal("multa_no_show"));
    }

    private record Linha(String codigo, String parceiroId, String hotelId, String tipo, Estadia estadia,
                         int adultos, Hospede hospede, BigDecimal subtotal,
                         BigDecimal taxaServico, BigDecimal total, StatusReserva status,
                         long versao, Instant criadaEm, Cancelamento cancelamento,
                         BigDecimal multaNoShow) {

        Reserva reserva(List<DiariaReservada> diarias) {
            return Reserva.reconstituir(codigo, parceiroId, hotelId, tipo, estadia, adultos, hospede,
                    new Preco(diarias, subtotal, taxaServico, total), status, versao, criadaEm, cancelamento,
                    multaNoShow);
        }
    }
}
