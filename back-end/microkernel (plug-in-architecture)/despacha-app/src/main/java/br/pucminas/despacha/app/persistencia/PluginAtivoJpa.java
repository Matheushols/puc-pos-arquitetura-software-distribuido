package br.pucminas.despacha.app.persistencia;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

interface PluginAtivoJpa extends JpaRepository<PluginAtivoEntity, Long> {

    Optional<PluginAtivoEntity> findByLojaIdAndPluginId(long lojaId, String pluginId);

    List<PluginAtivoEntity> findByLojaIdAndAtivoTrueOrderById(long lojaId);
}
