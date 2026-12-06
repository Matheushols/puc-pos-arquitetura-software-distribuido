package br.pucminas.despacha.app.persistencia;

import org.springframework.data.jpa.repository.JpaRepository;

interface OpcaoFreteJpa extends JpaRepository<OpcaoFreteEntity, Long> {
}
