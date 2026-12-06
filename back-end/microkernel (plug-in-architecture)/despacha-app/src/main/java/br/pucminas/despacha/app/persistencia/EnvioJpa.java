package br.pucminas.despacha.app.persistencia;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface EnvioJpa extends JpaRepository<EnvioEntity, Long> {

    boolean existsByCotacaoId(long cotacaoId);

    @Query(value = "select nextval('envio_seq')", nativeQuery = true)
    long proximoNumero();
}
