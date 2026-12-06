package br.pucminas.despacha.app.persistencia;

import org.springframework.data.jpa.repository.JpaRepository;

interface CotacaoJpa extends JpaRepository<CotacaoEntity, Long> {
}
