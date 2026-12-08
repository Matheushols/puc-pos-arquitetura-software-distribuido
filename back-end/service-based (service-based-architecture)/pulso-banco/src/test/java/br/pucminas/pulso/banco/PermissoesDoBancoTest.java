package br.pucminas.pulso.banco;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Section 9.2: the ownership rules are enforced by the database, so breaking them is a runtime error. */
class PermissoesDoBancoTest {

    private static final String PERMISSAO_NEGADA = "42501";

    /** Schemas each service owns. Matriculas also owns the common tables. */
    private static final Map<Servico, List<String>> ESQUEMAS_PROPRIOS = Map.of(
            Servico.MATRICULAS, List.of("comum", "matriculas"),
            Servico.FINANCEIRO, List.of("financeiro"),
            Servico.ACESSO, List.of("acesso"),
            Servico.AULAS, List.of("aulas"));

    private static BancoPulso banco;

    @BeforeAll
    static void iniciar() {
        banco = BancoPulso.iniciar();
    }

    @Test
    @DisplayName("Nenhum serviço pode escrever em tabela de esquema alheio")
    void soODonoEscreve() throws SQLException {
        List<String> violacoes = new ArrayList<>();
        for (String[] relacao : relacoes("r")) {
            for (Servico servico : Servico.values()) {
                boolean dono = ESQUEMAS_PROPRIOS.get(servico).contains(relacao[0]);
                if (!dono && podeEscrever(servico, relacao[0] + "." + relacao[1])) {
                    violacoes.add(servico.usuario() + " escreve em " + relacao[0] + "." + relacao[1]);
                }
            }
        }
        assertThat(violacoes).isEmpty();
    }

    @Test
    @DisplayName("Fora do esquema comum, um serviço só lê de outro esquema as visões publicadas")
    void leituraEntreAreasSoPorVisoes() throws SQLException {
        List<String> violacoes = new ArrayList<>();
        for (String[] relacao : relacoes("r")) {
            if (relacao[0].equals("comum")) {
                continue;
            }
            for (Servico servico : Servico.values()) {
                boolean dono = ESQUEMAS_PROPRIOS.get(servico).contains(relacao[0]);
                if (!dono && podeLer(servico, relacao[0] + "." + relacao[1])) {
                    violacoes.add(servico.usuario() + " lê a tabela " + relacao[0] + "." + relacao[1]);
                }
            }
        }
        assertThat(violacoes).isEmpty();
    }

    @Test
    @DisplayName("Toda visão legível por outro serviço segue o prefixo vw_")
    void visoesPublicadasTemPrefixo() throws SQLException {
        for (String[] visao : relacoes("v")) {
            assertThat(visao[1]).as("visão %s.%s", visao[0], visao[1]).startsWith("vw_");
        }
    }

    @Test
    @DisplayName("svc_aulas não cadastra alunos: o dono do esquema comum é o Matrículas")
    void aulasNaoEscreveEmComum() {
        assertThatThrownBy(() -> executarComo(Servico.AULAS,
                "insert into comum.aluno (nome, cpf, email, nascimento, codigo_carteirinha) "
                        + "values ('X', '00000000000', 'x@x', '2000-01-01', 'X')"))
                .isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo(PERMISSAO_NEGADA));
    }

    @Test
    @DisplayName("svc_aulas não cria tabela no esquema financeiro")
    void aulasNaoCriaTabelaEmFinanceiro() {
        assertThatThrownBy(() -> executarComo(Servico.AULAS, "create table financeiro.intrusa (id int)"))
                .isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo(PERMISSAO_NEGADA));
    }

    @Test
    @DisplayName("LGPD: o Acesso lê o nome do aluno, mas não o CPF")
    void acessoNaoLeCpf() throws SQLException {
        executarComo(Servico.ACESSO, "select id, nome, codigo_carteirinha from comum.aluno");

        assertThatThrownBy(() -> executarComo(Servico.ACESSO, "select cpf from comum.aluno"))
                .isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo(PERMISSAO_NEGADA));
    }

    @Test
    @DisplayName("T31: svc_aulas tenta UPDATE financeiro.mensalidade e o banco recusa")
    void t31AulasNaoAlteraMensalidade() throws SQLException {
        assumeTrue(existe("financeiro", "mensalidade"), "o Financeiro ainda não tem migrações");

        assertThatThrownBy(() -> executarComo(Servico.AULAS, "update financeiro.mensalidade set status = 'PAGA'"))
                .isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo(PERMISSAO_NEGADA));
    }

    private static void executarComo(Servico servico, String sql) throws SQLException {
        try (Connection conexao = banco.como(servico).getConnection(); Statement comando = conexao.createStatement()) {
            comando.execute(sql);
        }
    }

    /** Relations of the five schemas, of the given kind: r for tables, v for views. */
    private static List<String[]> relacoes(String tipo) throws SQLException {
        String sql = """
                select n.nspname, c.relname from pg_class c join pg_namespace n on n.oid = c.relnamespace
                where c.relkind = ? and n.nspname in ('comum', 'matriculas', 'aulas', 'acesso', 'financeiro')
                  and c.relname <> 'flyway_schema_history'
                """;
        List<String[]> relacoes = new ArrayList<>();
        try (Connection conexao = banco.admin().getConnection(); PreparedStatement consulta = conexao.prepareStatement(sql)) {
            consulta.setString(1, tipo);
            try (ResultSet linhas = consulta.executeQuery()) {
                while (linhas.next()) {
                    relacoes.add(new String[]{linhas.getString(1), linhas.getString(2)});
                }
            }
        }
        return relacoes;
    }

    private static boolean existe(String esquema, String tabela) throws SQLException {
        return relacoes("r").stream().anyMatch(r -> r[0].equals(esquema) && r[1].equals(tabela));
    }

    private static boolean podeEscrever(Servico servico, String tabela) throws SQLException {
        return privilegio(servico, tabela, "INSERT,UPDATE,DELETE,TRUNCATE");
    }

    private static boolean podeLer(Servico servico, String tabela) throws SQLException {
        return privilegio(servico, tabela, "SELECT");
    }

    private static boolean privilegio(Servico servico, String tabela, String privilegios) throws SQLException {
        try (Connection conexao = banco.admin().getConnection();
             PreparedStatement consulta = conexao.prepareStatement("select has_table_privilege(?, ?, ?)")) {
            consulta.setString(1, servico.usuario());
            consulta.setString(2, tabela);
            consulta.setString(3, privilegios);
            try (ResultSet linha = consulta.executeQuery()) {
                linha.next();
                return linha.getBoolean(1);
            }
        }
    }
}
