package br.pucminas.bloco.adaptadores.saida.jdbc;

import br.pucminas.bloco.casosdeuso.portas.RepositorioReservas;
import br.pucminas.bloco.entidades.AreaComum;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.Reserva;
import br.pucminas.bloco.entidades.ReservaId;
import br.pucminas.bloco.entidades.StatusReserva;
import br.pucminas.bloco.entidades.UnidadeId;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * RN11 lives in the database: a partial unique index on (condominium, area, day) for confirmed bookings. Two
 * simultaneous inserts cannot both pass it, and the second one does nothing instead of failing.
 */
@Repository
public class RepositorioReservasJdbc implements RepositorioReservas {

    private final JdbcClient jdbc;

    public RepositorioReservasJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean reservarSeLivre(Reserva r) {
        return jdbc.sql("""
                        insert into reserva (id, condominio_id, unidade_id, area, dia, status, criada_em)
                        values (:id, :condominio, :unidade, :area, :dia, :status, :criadaEm)
                        on conflict (condominio_id, area, dia) where status = 'CONFIRMADA' do nothing
                        """)
                .param("id", r.id().valor())
                .param("condominio", r.condominio().valor())
                .param("unidade", r.unidade().valor())
                .param("area", r.area().name())
                .param("dia", r.dia())
                .param("status", r.status().name())
                .param("criadaEm", Colunas.timestamp(r.criadaEm()))
                .update() == 1;
    }

    @Override
    public Optional<Reserva> porIdParaAtualizar(ReservaId id) {
        return jdbc.sql("select * from reserva where id = :id for update").param("id", id.valor())
                .query(RepositorioReservasJdbc::reserva).optional();
    }

    @Override
    public void atualizar(Reserva r) {
        jdbc.sql("update reserva set status = :status, cancelada_em = :canceladaEm where id = :id")
                .param("status", r.status().name())
                .param("canceladaEm", Colunas.timestamp(r.canceladaEm()))
                .param("id", r.id().valor())
                .update();
    }

    @Override
    public boolean unidadeJaReservouNoMes(UnidadeId unidade, AreaComum area, YearMonth mes) {
        return jdbc.sql("""
                        select count(*) from reserva
                        where unidade_id = :unidade and area = :area and status = 'CONFIRMADA'
                          and dia between :inicio and :fim
                        """)
                .param("unidade", unidade.valor())
                .param("area", area.name())
                .param("inicio", mes.atDay(1))
                .param("fim", mes.atEndOfMonth())
                .query(Integer.class).single() > 0;
    }

    @Override
    public Set<LocalDate> diasOcupados(CondominioId condominio, AreaComum area, LocalDate de, LocalDate ate) {
        return new HashSet<>(jdbc.sql("""
                        select dia from reserva
                        where condominio_id = :condominio and area = :area and status = 'CONFIRMADA'
                          and dia between :de and :ate
                        """)
                .param("condominio", condominio.valor())
                .param("area", area.name())
                .param("de", de)
                .param("ate", ate)
                .query((rs, linha) -> Colunas.data(rs, "dia")).list());
    }

    private static Reserva reserva(ResultSet rs, int linha) throws SQLException {
        return Reserva.reconstituir(new ReservaId(Colunas.uuid(rs, "id")),
                new CondominioId(rs.getString("condominio_id")), new UnidadeId(Colunas.uuid(rs, "unidade_id")),
                AreaComum.valueOf(rs.getString("area")), Colunas.data(rs, "dia"), Colunas.instante(rs, "criada_em"),
                StatusReserva.valueOf(rs.getString("status")), Colunas.instante(rs, "cancelada_em"));
    }
}
