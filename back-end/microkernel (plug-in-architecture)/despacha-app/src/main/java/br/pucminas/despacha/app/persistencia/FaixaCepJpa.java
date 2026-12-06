package br.pucminas.despacha.app.persistencia;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

interface FaixaCepJpa extends JpaRepository<FaixaCepEntity, Long> {

    @Query("select f from FaixaCepEntity f where :cep between f.cepInicio and f.cepFim")
    List<FaixaCepEntity> contendo(@Param("cep") String cep);
}
