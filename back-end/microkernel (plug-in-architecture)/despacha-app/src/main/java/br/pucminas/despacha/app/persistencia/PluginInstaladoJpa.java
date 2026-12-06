package br.pucminas.despacha.app.persistencia;

import org.springframework.data.jpa.repository.JpaRepository;

interface PluginInstaladoJpa extends JpaRepository<PluginInstaladoEntity, String> {
}
