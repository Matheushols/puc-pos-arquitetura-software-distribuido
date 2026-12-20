package br.pucminas.martelo.teste;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import br.pucminas.martelo.aplicacao.AbrirLote;
import br.pucminas.martelo.aplicacao.GestaoDeHabilitacoes;
import br.pucminas.martelo.aplicacao.GestaoDeLeiloes;
import br.pucminas.martelo.dominio.CadastroLote;

/** A new auction with lot 14 of section 16, independent of the other tests. */
public final class Pregao {

    public static final int LOTE = 14;

    private final InstanciaDeTeste instancia;
    public final String leilao;

    public Pregao(InstanciaDeTeste instancia) {
        this(instancia, Duration.ofMinutes(2));
    }

    public Pregao(InstanciaDeTeste instancia, Duration duracao) {
        this.instancia = instancia;
        this.leilao = instancia.bean(GestaoDeLeiloes.class).criar("Nelore de Primavera", Instant.parse("2027-03-13T23:00:00Z"),
                new BigDecimal("5.00")).codigo();
        incluirLote(LOTE, duracao);
    }

    public Pregao comLote(int numero) {
        incluirLote(numero, Duration.ofMinutes(2));
        return this;
    }

    private void incluirLote(int numero, Duration duracao) {
        instancia.bean(GestaoDeLeiloes.class).incluirLote(leilao, new CadastroLote(numero, "30 novilhas nelore", 30,
                new BigDecimal("2800.00"), new BigDecimal("50.00"), duracao));
    }

    public Pregao abrir() {
        instancia.bean(AbrirLote.class).executar(leilao, LOTE);
        return this;
    }

    public UUID comprador(String nome, String cidade, String limite) {
        UUID usuario = UUID.randomUUID();
        habilitar(usuario, nome, cidade, limite);
        return usuario;
    }

    public void habilitar(UUID usuario, String nome, String cidade, String limite) {
        GestaoDeHabilitacoes gestao = instancia.bean(GestaoDeHabilitacoes.class);
        var pedido = gestao.solicitar(leilao, usuario, nome, "12345678901", cidade);
        gestao.aprovar(leilao, pedido.compradorId(), new BigDecimal(limite), "operador");
    }

    public UUID comprador(String nome) {
        return comprador(nome, "Uberaba/MG", "10000000.00");
    }

    public ClienteDeTeste conectar(InstanciaDeTeste onde, UUID usuario) {
        ClienteDeTeste cliente = ClienteDeTeste.conectar(onde, usuario, "comprador").entrar(leilao);
        cliente.proxima("ESTADO_LOTE");
        return cliente;
    }

    public long contar(String sql) {
        return instancia.jdbc().sql("SELECT count(*) FROM lote l JOIN leilao le ON le.id = l.leilao_id " + sql
                + " AND le.codigo = :leilao").param("leilao", leilao).query(Long.class).single();
    }

    public long lances(String condicao) {
        return contar("JOIN lance la ON la.lote_id = l.id WHERE " + condicao);
    }

    public long eventos() {
        return contar("JOIN evento_lote e ON e.lote_id = l.id WHERE true");
    }

    public String status() {
        return instancia.jdbc().sql("""
                SELECT l.status FROM lote l JOIN leilao le ON le.id = l.leilao_id WHERE le.codigo = :leilao
                """).param("leilao", leilao).query(String.class).single();
    }

    /** Writes events straight into the database, as if Redis had lost them. */
    public void registrarSemPublicar(long de, long ate) {
        instancia.jdbc().sql("""
                INSERT INTO evento_lote (lote_id, sequencia, tipo, dados, instante)
                SELECT l.id, s, 'LANCE_ACEITO', '{"valor": "2800.00"}', now()
                FROM lote l JOIN leilao le ON le.id = l.leilao_id, generate_series(:de, :ate) s
                WHERE le.codigo = :leilao
                """).param("de", de).param("ate", ate).param("leilao", leilao).update();
        instancia.jdbc().sql("""
                UPDATE lote SET sequencia = :ate WHERE leilao_id = (SELECT id FROM leilao WHERE codigo = :leilao)
                """).param("ate", ate).param("leilao", leilao).update();
    }
}
