/** Bounded context Anúncios (supporting subdomain): listed homes, asking rent and availability. */
@ApplicationModule(displayName = "Anúncios", allowedDependencies = {"comum", "linguagem", "plataforma"})
@BoundedContext(name = "Anúncios")
package br.pucminas.chave.anuncios;

import org.jmolecules.ddd.annotation.BoundedContext;
import org.springframework.modulith.ApplicationModule;
