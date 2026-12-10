package br.pucminas.plateia.leitor;

import br.pucminas.plateia.modelo.Bloco;
import br.pucminas.plateia.modelo.ContadorSetor;
import br.pucminas.plateia.modelo.CotaCpf;
import br.pucminas.plateia.modelo.CotaShow;
import br.pucminas.plateia.modelo.EstadoLugar;
import br.pucminas.plateia.modelo.EstadoReserva;
import br.pucminas.plateia.modelo.Ingresso;
import br.pucminas.plateia.modelo.ItemReserva;
import br.pucminas.plateia.modelo.Json;
import br.pucminas.plateia.modelo.Lugar;
import br.pucminas.plateia.modelo.NomesGrade;
import br.pucminas.plateia.modelo.Reserva;
import br.pucminas.plateia.modelo.Setor;
import br.pucminas.plateia.modelo.Show;
import br.pucminas.plateia.modelo.TipoIngresso;
import br.pucminas.plateia.modelo.TipoSetor;
import com.fasterxml.jackson.core.type.TypeReference;
import com.hazelcast.core.HazelcastInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Rebuilds the grid from the database (section 9.5). Counters and quotas have no table: they are derived from the
 * seats, the reservations and their items, which is exactly what they summarize. The waiting room is not loaded:
 * it is ephemeral by design (section 7.2).
 */
public class CarregadorGrade {

    private static final Logger LOG = LoggerFactory.getLogger(CarregadorGrade.class);
    private static final int LOTE = 5_000;
    private static final Set<EstadoReserva> CONTAM_NAS_COTAS = Set.of(EstadoReserva.ATIVA, EstadoReserva.PAGA);

    private final JdbcTemplate jdbc;
    private final HazelcastInstance grade;

    public CarregadorGrade(JdbcTemplate jdbc, HazelcastInstance grade) {
        this.jdbc = jdbc;
        this.grade = grade;
    }

    public boolean gradeJaPronta() {
        return grade.getMap(NomesGrade.CONTROLE).containsKey(NomesGrade.GRADE_PRONTA);
    }

    public void carregar() {
        List<Show> shows = jdbc.query("SELECT * FROM show", CarregadorGrade::show);
        List<Setor> setores = jdbc.query("SELECT * FROM setor", CarregadorGrade::setor);
        Map<String, Reserva> reservas = reservas();
        List<Lugar> lugares = lugares(reservas);
        List<Ingresso> ingressos = jdbc.query("SELECT * FROM ingresso", CarregadorGrade::ingresso);

        colocar(NomesGrade.LUGARES, lugares.stream().collect(Collectors.toMap(Lugar::lugarId, l -> l)));
        colocar(NomesGrade.RESERVAS, reservas);
        colocar(NomesGrade.INGRESSOS, ingressos.stream().collect(Collectors.toMap(Ingresso::codigo, i -> i)));
        colocar(NomesGrade.CONTADORES, contadores(setores, lugares, reservas.values()));
        colocar(NomesGrade.COTAS, cotas(shows, reservas.values()));
        colocar(NomesGrade.COTAS_CPF, cotasCpf(reservas.values()));
        setores.forEach(setor -> grade.getReplicatedMap(NomesGrade.SETORES).put(setor.setorId(), setor));
        shows.forEach(show -> grade.getReplicatedMap(NomesGrade.SHOWS).put(show.showId(), show));
        LOG.info("Grade carregada: {} shows, {} setores, {} lugares, {} reservas, {} ingressos",
                shows.size(), setores.size(), lugares.size(), reservas.size(), ingressos.size());
    }

    public void marcarPronta() {
        grade.getMap(NomesGrade.CONTROLE).put(NomesGrade.GRADE_PRONTA, "true");
        LOG.info("Grade marcada como pronta: as unidades passam a aceitar requisições");
    }

    // ---------------------------------------------------------------- reading the database

    private Map<String, Reserva> reservas() {
        Map<String, List<ItemReserva>> itens = new HashMap<>();
        jdbc.query("SELECT * FROM item_reserva ORDER BY reserva_id, ordem", (ResultSet linha) -> {
            itens.computeIfAbsent(linha.getString("reserva_id"), id -> new ArrayList<>()).add(new ItemReserva(
                    linha.getString("lugar_id"), linha.getString("hash_cpf"), linha.getString("cpf_cifrado"),
                    TipoIngresso.valueOf(linha.getString("tipo")), linha.getBigDecimal("preco")));
        });
        Map<String, Map<String, String>> codigoPorLugar = new HashMap<>();
        jdbc.query("SELECT reserva_id, lugar_id, codigo FROM ingresso", (ResultSet linha) -> {
            codigoPorLugar.computeIfAbsent(linha.getString("reserva_id"), id -> new HashMap<>())
                    .put(linha.getString("lugar_id"), linha.getString("codigo"));
        });
        Map<String, Reserva> reservas = new LinkedHashMap<>();
        jdbc.query("SELECT * FROM reserva", (ResultSet linha) -> {
            String id = linha.getString("id");
            List<ItemReserva> daReserva = itens.getOrDefault(id, List.of());
            Map<String, String> codigos = codigoPorLugar.getOrDefault(id, Map.of());
            List<String> ingressos = daReserva.stream().map(ItemReserva::lugarId)
                    .filter(java.util.Objects::nonNull).filter(codigos::containsKey).map(codigos::get).toList();
            reservas.put(id, new Reserva(id, linha.getString("show_id"), linha.getString("setor_id"), daReserva,
                    linha.getBigDecimal("subtotal"), linha.getBigDecimal("taxa"), linha.getBigDecimal("total"),
                    instante(linha.getTimestamp("criada_em")), instante(linha.getTimestamp("expira_em")),
                    EstadoReserva.valueOf(linha.getString("estado")), linha.getString("id_pagamento"), ingressos,
                    linha.getLong("versao")));
        });
        return reservas;
    }

    /**
     * A seat held by a reservation that did not survive (its change was lost with every unit) goes back to stock:
     * the version goes up, so the next change of that seat still wins in the database.
     */
    private List<Lugar> lugares(Map<String, Reserva> reservas) {
        return jdbc.query("SELECT * FROM lugar", CarregadorGrade::lugar).stream()
                .map(lugar -> {
                    boolean orfao = lugar.estado() == EstadoLugar.RESERVADO
                            && (lugar.reservaId() == null || !reservas.containsKey(lugar.reservaId())
                            || !reservas.get(lugar.reservaId()).ativa());
                    return orfao ? lugar.liberar() : lugar;
                })
                .toList();
    }

    // ---------------------------------------------------------------- what has no table

    static Map<String, ContadorSetor> contadores(List<Setor> setores, List<Lugar> lugares,
                                                 java.util.Collection<Reserva> reservas) {
        Map<String, Map<EstadoLugar, Long>> porEstado = lugares.stream().collect(Collectors.groupingBy(
                Lugar::setorId, Collectors.groupingBy(Lugar::estado, Collectors.counting())));
        Map<String, Integer> reservadosPorSetor = reservas.stream().filter(Reserva::ativa)
                .collect(Collectors.groupingBy(Reserva::setorId, Collectors.summingInt(Reserva::quantidade)));
        Map<String, ContadorSetor> contadores = new HashMap<>();
        for (Setor setor : setores) {
            Map<EstadoLugar, Long> estados = porEstado.getOrDefault(setor.setorId(), Map.of());
            int vendidos = estados.getOrDefault(EstadoLugar.VENDIDO, 0L).intValue();
            int reservados = setor.tipo() == TipoSetor.NUMERADO
                    ? estados.getOrDefault(EstadoLugar.RESERVADO, 0L).intValue()
                    : reservadosPorSetor.getOrDefault(setor.setorId(), 0);
            contadores.put(setor.setorId(), new ContadorSetor(setor.setorId(),
                    setor.capacidade() - vendidos - reservados, reservados, vendidos));
        }
        return contadores;
    }

    static Map<String, CotaShow> cotas(List<Show> shows, java.util.Collection<Reserva> reservas) {
        Map<String, Integer> meias = reservas.stream().filter(r -> CONTAM_NAS_COTAS.contains(r.estado()))
                .collect(Collectors.groupingBy(Reserva::showId, Collectors.summingInt(Reserva::meias)));
        return shows.stream().collect(Collectors.toMap(Show::showId,
                show -> new CotaShow(show.showId(), meias.getOrDefault(show.showId(), 0), show.cotaMeia())));
    }

    static Map<String, CotaCpf> cotasCpf(java.util.Collection<Reserva> reservas) {
        Map<String, CotaCpf> cotas = new HashMap<>();
        reservas.stream().filter(r -> CONTAM_NAS_COTAS.contains(r.estado())).forEach(reserva ->
                reserva.itens().forEach(item -> cotas.merge(
                        NomesGrade.chaveCotaCpf(reserva.showId(), item.hashCpf()),
                        new CotaCpf(item.hashCpf(), 1),
                        (atual, mais) -> atual.somar(1))));
        return cotas;
    }

    private <V> void colocar(String mapa, Map<String, V> valores) {
        Map<String, V> lote = new HashMap<>();
        for (Map.Entry<String, V> valor : valores.entrySet()) {
            lote.put(valor.getKey(), valor.getValue());
            if (lote.size() == LOTE) {
                grade.<String, V>getMap(mapa).putAll(lote);
                lote.clear();
            }
        }
        grade.<String, V>getMap(mapa).putAll(lote);
    }

    // ---------------------------------------------------------------- rows to records

    private static Show show(ResultSet linha, int n) throws SQLException {
        return new Show(linha.getString("id"), linha.getString("nome"), linha.getString("local"),
                instante(linha.getTimestamp("abertura")), instante(linha.getTimestamp("inicio")),
                linha.getInt("lotacao"), linha.getInt("cota_meia"), linha.getBigDecimal("taxa_conveniencia"));
    }

    private static Setor setor(ResultSet linha, int n) throws SQLException {
        try {
            List<Bloco> blocos = Json.MAPPER.readValue(linha.getString("blocos"), new TypeReference<>() {
            });
            return new Setor(linha.getString("id"), linha.getString("show_id"), linha.getString("nome"),
                    TipoSetor.valueOf(linha.getString("tipo")), linha.getBigDecimal("preco_inteira"),
                    linha.getInt("capacidade"), blocos);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new SQLException("Blocos ilegíveis no setor " + linha.getString("id"), e);
        }
    }

    private static Lugar lugar(ResultSet linha, int n) throws SQLException {
        return new Lugar(linha.getString("id"), linha.getString("setor_id"), linha.getString("fila"),
                linha.getInt("numero"), EstadoLugar.valueOf(linha.getString("estado")), linha.getString("reserva_id"),
                linha.getLong("versao"));
    }

    private static Ingresso ingresso(ResultSet linha, int n) throws SQLException {
        return new Ingresso(linha.getString("codigo"), linha.getString("reserva_id"), linha.getString("show_id"),
                linha.getString("setor_id"), linha.getString("lugar_id"), TipoIngresso.valueOf(linha.getString("tipo")),
                linha.getString("hash_cpf"), linha.getString("cpf_cifrado"), linha.getString("qr"),
                linha.getBoolean("utilizado"), instante(linha.getTimestamp("utilizado_em")), linha.getLong("versao"));
    }

    private static Instant instante(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
