package br.coop.sol.adesao.interno;

import br.coop.sol.adesao.Assinante;
import br.coop.sol.adesao.NovaAdesao;
import br.coop.sol.adesao.StatusAssinante;
import br.coop.sol.adesao.Unidade;
import br.coop.sol.plataforma.cifra.Cifrador;
import br.coop.sol.plataforma.seguranca.CredenciaisDeAssinantes;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Encrypts on the way in and decrypts on the way out: nobody else sees the stored form of personal data. */
@Repository
public class RepositorioDeAssinantes implements CredenciaisDeAssinantes {

    private final JdbcClient jdbc;
    private final Cifrador cifrador;

    RepositorioDeAssinantes(JdbcClient jdbc, Cifrador cifrador) {
        this.jdbc = jdbc;
        this.cifrador = cifrador;
    }

    /** False when the CPF or one of the units is already registered. */
    public boolean incluir(UUID id, NovaAdesao nova, String senhaHash, Instant agora) {
        try {
            jdbc.sql("""
                            INSERT INTO adesao.assinante (id, nome_cifrado, cpf_hash, senha_hash, status, solicitado_em)
                            VALUES (?, ?, ?, ?, 'SOLICITADO', ?)""")
                    .params(id, cifrador.cifrar(nova.nome()), cifrador.hashDeBusca(nova.cpf().numero()), senhaHash,
                            Timestamp.from(agora))
                    .update();
            nova.unidades().forEach(unidade -> incluir(id, unidade));
            return true;
        } catch (DuplicateKeyException repetido) {
            return false;
        }
    }

    private void incluir(UUID assinanteId, Unidade unidade) {
        jdbc.sql("""
                        INSERT INTO adesao.unidade_consumidora
                            (numero_uc, assinante_id, distribuidora, consumo_medio_cifrado)
                        VALUES (?, ?, ?, ?)""")
                .params(unidade.numeroUc(), assinanteId, unidade.distribuidora(),
                        cifrador.cifrar(unidade.consumoMedioKwh().toPlainString()))
                .update();
    }

    public boolean travar(UUID id) {
        return jdbc.sql("SELECT 1 FROM adesao.assinante WHERE id = ? FOR UPDATE").param(id)
                .query(Integer.class).optional().isPresent();
    }

    public Optional<Assinante> buscar(UUID id) {
        return jdbc.sql("SELECT * FROM adesao.assinante WHERE id = ?").param(id)
                .query((linha, numero) -> new Assinante(id, cifrador.decifrar(linha.getString("nome_cifrado")),
                        StatusAssinante.valueOf(linha.getString("status")), linha.getObject("usina_id", UUID.class),
                        linha.getObject("ativo_desde", LocalDate.class), linha.getObject("sai_em", LocalDate.class),
                        unidades(id)))
                .optional();
    }

    private List<Unidade> unidades(UUID assinanteId) {
        return jdbc.sql("SELECT * FROM adesao.unidade_consumidora WHERE assinante_id = ? ORDER BY numero_uc")
                .param(assinanteId)
                .query((linha, numero) -> new Unidade(linha.getString("numero_uc"), linha.getString("distribuidora"),
                        new BigDecimal(cifrador.decifrar(linha.getString("consumo_medio_cifrado")))))
                .list();
    }

    /** RF09, in order of arrival. */
    public List<UUID> filaDeEspera(UUID usinaId) {
        return jdbc.sql("""
                        SELECT id FROM adesao.assinante
                        WHERE usina_id = ? AND status = 'EM_ESPERA' ORDER BY espera_desde, id FOR UPDATE""")
                .param(usinaId).query(UUID.class).list();
    }

    public void colocarNaEspera(UUID id, UUID usinaId, Instant agora) {
        jdbc.sql("UPDATE adesao.assinante SET status = 'EM_ESPERA', usina_id = ?, espera_desde = ? WHERE id = ?")
                .params(usinaId, Timestamp.from(agora), id).update();
    }

    public void aprovar(UUID id, UUID usinaId, LocalDate ativoDesde) {
        jdbc.sql("""
                        UPDATE adesao.assinante
                        SET status = 'APROVADO', usina_id = ?, ativo_desde = ?, espera_desde = NULL WHERE id = ?""")
                .params(usinaId, ativoDesde, id).update();
    }

    /** Only the lists the distributor really received make somebody active (RN04). */
    public void confirmarNaLista(List<String> unidades) {
        jdbc.sql("""
                        UPDATE adesao.assinante SET na_lista = TRUE
                        WHERE status = 'APROVADO' AND id IN (
                            SELECT assinante_id FROM adesao.unidade_consumidora WHERE numero_uc = ANY (?))""")
                .param(unidades.toArray(String[]::new)).update();
    }

    public void registrarSaida(UUID id, LocalDate saiEm) {
        jdbc.sql("UPDATE adesao.assinante SET status = 'SAINDO', sai_em = ? WHERE id = ?").params(saiEm, id).update();
    }

    public void concluirTransicoes(LocalDate hoje) {
        jdbc.sql("UPDATE adesao.assinante SET status = 'ATIVO' WHERE status = 'APROVADO' AND na_lista AND ativo_desde <= ?")
                .param(hoje).update();
        jdbc.sql("UPDATE adesao.assinante SET status = 'ENCERRADO' WHERE status = 'SAINDO' AND sai_em <= ?")
                .param(hoje).update();
    }

    @Override
    public Optional<Credencial> daUnidade(String numeroUc) {
        return jdbc.sql("""
                        SELECT a.id, a.senha_hash FROM adesao.assinante a
                        JOIN adesao.unidade_consumidora u ON u.assinante_id = a.id
                        WHERE u.numero_uc = ? AND a.senha_hash IS NOT NULL""")
                .param(numeroUc)
                .query((linha, numero) -> {
                    UUID id = linha.getObject("id", UUID.class);
                    return new Credencial(id, linha.getString("senha_hash"), numerosDasUnidades(id));
                })
                .optional();
    }

    private Set<String> numerosDasUnidades(UUID assinanteId) {
        return jdbc.sql("SELECT numero_uc FROM adesao.unidade_consumidora WHERE assinante_id = ?").param(assinanteId)
                .query(String.class).list().stream().collect(Collectors.toUnmodifiableSet());
    }
}
