package br.pucminas.despacha.app.persistencia;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

interface RegraFreteGratisJpa extends JpaRepository<RegraFreteGratisEntity, Long> {

    Optional<RegraFreteGratisEntity> findByLojaId(long lojaId);
}
