package br.pucminas.despacha.app.persistencia;

import org.springframework.data.jpa.repository.JpaRepository;

interface LojaJpa extends JpaRepository<LojaEntity, Long> {

    boolean existsByCnpj(String cnpj);
}
