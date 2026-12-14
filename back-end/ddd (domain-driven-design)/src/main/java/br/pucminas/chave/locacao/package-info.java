/** Bounded context Locação (core subdomain): proposal, tenant analysis, guarantee, lease, rent review, exit. */
@ApplicationModule(displayName = "Locação", allowedDependencies = {"comum", "linguagem", "plataforma"})
@BoundedContext(name = "Locação")
package br.pucminas.chave.locacao;

import org.jmolecules.ddd.annotation.BoundedContext;
import org.springframework.modulith.ApplicationModule;
