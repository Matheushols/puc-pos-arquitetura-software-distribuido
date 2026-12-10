package br.pucminas.plateia.gravador;

import br.pucminas.plateia.modelo.Ingresso;
import br.pucminas.plateia.modelo.ItemReserva;
import br.pucminas.plateia.modelo.Json;
import br.pucminas.plateia.modelo.Lugar;
import br.pucminas.plateia.modelo.Mudanca;
import br.pucminas.plateia.modelo.Reserva;
import br.pucminas.plateia.modelo.Setor;
import br.pucminas.plateia.modelo.Show;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

/**
 * Applies one change. Two rules make the database converge on the grid whatever Kafka does: a change already
 * applied is skipped by its id (T18), and a row is only overwritten by a higher version (T17).
 */
@Component
public class AplicadorPorVersao {

    private final JdbcTemplate jdbc;

    public AplicadorPorVersao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Returns false when the change had already been applied. */
    public boolean aplicar(Mudanca mudanca) {
        int nova = jdbc.update("""
                INSERT INTO mudanca_aplicada (mudanca_id, entidade, entidade_id, versao, ocorrida_em)
                VALUES (?, ?, ?, ?, ?) ON CONFLICT (mudanca_id) DO NOTHING""",
                mudanca.mudancaId(), mudanca.entidade().name(), mudanca.id(), mudanca.versao(),
                Timestamp.from(mudanca.ocorridaEm()));
        if (nova == 0) {
            return false;
        }
        switch (mudanca.entidade()) {
            case SHOW -> show(mudanca.estadoComo(Show.class), mudanca.versao());
            case SETOR -> setor(mudanca.estadoComo(Setor.class), mudanca.versao());
            case LUGAR -> lugar(mudanca.estadoComo(Lugar.class));
            case RESERVA -> reserva(mudanca.estadoComo(Reserva.class));
            case INGRESSO -> ingresso(mudanca.estadoComo(Ingresso.class));
        }
        return true;
    }

    private void show(Show show, long versao) {
        jdbc.update("""
                INSERT INTO show (id, nome, local, abertura, inicio, lotacao, cota_meia, taxa_conveniencia, versao)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (id) DO UPDATE SET nome = EXCLUDED.nome, local = EXCLUDED.local,
                    abertura = EXCLUDED.abertura, inicio = EXCLUDED.inicio, lotacao = EXCLUDED.lotacao,
                    cota_meia = EXCLUDED.cota_meia, taxa_conveniencia = EXCLUDED.taxa_conveniencia,
                    versao = EXCLUDED.versao
                WHERE show.versao < EXCLUDED.versao""",
                show.showId(), show.nome(), show.local(), ts(show.abertura()), ts(show.inicio()), show.lotacao(),
                show.cotaMeia(), show.taxaConveniencia(), versao);
    }

    private void setor(Setor setor, long versao) {
        jdbc.update("""
                INSERT INTO setor (id, show_id, nome, tipo, preco_inteira, capacidade, blocos, versao)
                VALUES (?, ?, ?, ?, ?, ?, CAST(? AS JSONB), ?)
                ON CONFLICT (id) DO UPDATE SET nome = EXCLUDED.nome, tipo = EXCLUDED.tipo,
                    preco_inteira = EXCLUDED.preco_inteira, capacidade = EXCLUDED.capacidade,
                    blocos = EXCLUDED.blocos, versao = EXCLUDED.versao
                WHERE setor.versao < EXCLUDED.versao""",
                setor.setorId(), setor.showId(), setor.nome(), setor.tipo().name(), setor.precoInteira(),
                setor.capacidade(), json(setor.blocos()), versao);
    }

    private void lugar(Lugar lugar) {
        jdbc.update("""
                INSERT INTO lugar (id, setor_id, fila, numero, estado, reserva_id, versao)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (id) DO UPDATE SET estado = EXCLUDED.estado, reserva_id = EXCLUDED.reserva_id,
                    versao = EXCLUDED.versao
                WHERE lugar.versao < EXCLUDED.versao""",
                lugar.lugarId(), lugar.setorId(), lugar.fila(), lugar.numero(), lugar.estado().name(),
                lugar.reservaId(), lugar.versao());
    }

    private void reserva(Reserva reserva) {
        int alteradas = jdbc.update("""
                INSERT INTO reserva (id, show_id, setor_id, estado, subtotal, taxa, total, criada_em, expira_em,
                                     id_pagamento, versao)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (id) DO UPDATE SET estado = EXCLUDED.estado, id_pagamento = EXCLUDED.id_pagamento,
                    versao = EXCLUDED.versao
                WHERE reserva.versao < EXCLUDED.versao""",
                reserva.reservaId(), reserva.showId(), reserva.setorId(), reserva.estado().name(), reserva.subtotal(),
                reserva.taxa(), reserva.total(), ts(reserva.criadaEm()), ts(reserva.expiraEm()),
                reserva.idPagamento(), reserva.versao());
        if (alteradas > 0) {
            itens(reserva.reservaId(), reserva.itens());
        }
    }

    /** Standing tickets only get a seat at the sale, so the items follow the newest version of the reservation. */
    private void itens(String reservaId, List<ItemReserva> itens) {
        jdbc.update("DELETE FROM item_reserva WHERE reserva_id = ?", reservaId);
        for (int ordem = 0; ordem < itens.size(); ordem++) {
            ItemReserva item = itens.get(ordem);
            jdbc.update("""
                    INSERT INTO item_reserva (reserva_id, ordem, lugar_id, hash_cpf, cpf_cifrado, tipo, preco)
                    VALUES (?, ?, ?, ?, ?, ?, ?)""",
                    reservaId, ordem, item.lugarId(), item.hashCpf(), item.cpfCifrado(), item.tipo().name(),
                    item.preco());
        }
    }

    private void ingresso(Ingresso ingresso) {
        jdbc.update("""
                INSERT INTO ingresso (codigo, reserva_id, show_id, setor_id, lugar_id, tipo, hash_cpf, cpf_cifrado, qr,
                                      utilizado, utilizado_em, versao)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (codigo) DO UPDATE SET utilizado = EXCLUDED.utilizado,
                    utilizado_em = EXCLUDED.utilizado_em, versao = EXCLUDED.versao
                WHERE ingresso.versao < EXCLUDED.versao""",
                ingresso.codigo(), ingresso.reservaId(), ingresso.showId(), ingresso.setorId(), ingresso.lugarId(),
                ingresso.tipo().name(), ingresso.hashCpf(), ingresso.cpfCifrado(), ingresso.qrAssinado(),
                ingresso.utilizado(), ts(ingresso.utilizadoEm()), ingresso.versao());
    }

    private static Timestamp ts(Instant instante) {
        return instante == null ? null : Timestamp.from(instante);
    }

    private static String json(Object valor) {
        try {
            return Json.MAPPER.writeValueAsString(valor);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException(e);
        }
    }
}
