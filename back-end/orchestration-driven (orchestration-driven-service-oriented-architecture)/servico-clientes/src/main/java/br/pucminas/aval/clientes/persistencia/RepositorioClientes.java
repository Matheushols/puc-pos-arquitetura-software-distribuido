package br.pucminas.aval.clientes.persistencia;

import br.pucminas.aval.clientes.dominio.TipoDocumento;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/** Customers are found by the CPF hash; the CPF itself is only stored encrypted. */
@Repository
public class RepositorioClientes {

    private final JdbcClient banco;

    public RepositorioClientes(JdbcClient banco) {
        this.banco = banco;
    }

    /** Registers or updates: the same CPF always keeps the same id. */
    public UUID salvar(String cpfHash, String cpfCifrado, String nome, LocalDate nascimento, String email,
                       String telefone, Instant agora) {
        return banco.sql("""
                        INSERT INTO cliente (id, cpf_hash, cpf_cifrado, nome, nascimento, email, telefone, atualizado_em)
                        VALUES (:id, :hash, :cifrado, :nome, :nascimento, :email, :telefone, :agora)
                        ON CONFLICT (cpf_hash) DO UPDATE SET nome = EXCLUDED.nome, nascimento = EXCLUDED.nascimento,
                            email = EXCLUDED.email, telefone = EXCLUDED.telefone, atualizado_em = EXCLUDED.atualizado_em
                        RETURNING id""")
                .param("id", UUID.randomUUID())
                .param("hash", cpfHash)
                .param("cifrado", cpfCifrado)
                .param("nome", nome)
                .param("nascimento", nascimento)
                .param("email", email)
                .param("telefone", telefone)
                .param("agora", Timestamp.from(agora))
                .query(UUID.class)
                .single();
    }

    public Optional<String> cpfHashDe(UUID clienteId) {
        return banco.sql("SELECT cpf_hash FROM cliente WHERE id = :id").param("id", clienteId)
                .query(String.class).optional();
    }

    public void guardarDocumento(UUID clienteId, TipoDocumento tipo, byte[] conteudoCifrado, Instant agora) {
        banco.sql("""
                        INSERT INTO documento (id, cliente_id, tipo, conteudo_cifrado, enviado_em)
                        VALUES (:id, :cliente, :tipo, :conteudo, :agora)""")
                .param("id", UUID.randomUUID())
                .param("cliente", clienteId)
                .param("tipo", tipo.name())
                .param("conteudo", conteudoCifrado)
                .param("agora", Timestamp.from(agora))
                .update();
    }

    public int documentosDe(UUID clienteId) {
        return banco.sql("SELECT count(*) FROM documento WHERE cliente_id = :id").param("id", clienteId)
                .query(Integer.class).single();
    }

    public void registrarVerificacao(UUID clienteId, boolean aprovada, String referencia, Instant agora) {
        banco.sql("""
                        INSERT INTO verificacao_identidade (id, cliente_id, resultado, provedor_ref, verificada_em)
                        VALUES (:id, :cliente, :resultado, :ref, :agora)""")
                .param("id", UUID.randomUUID())
                .param("cliente", clienteId)
                .param("resultado", aprovada ? "APROVADA" : "RECUSADA")
                .param("ref", referencia)
                .param("agora", Timestamp.from(agora))
                .update();
    }
}
