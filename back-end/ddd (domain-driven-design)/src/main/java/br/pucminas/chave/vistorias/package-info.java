/** Bounded context Vistorias (supporting subdomain): move-in and move-out inspections and repairs. */
@ApplicationModule(displayName = "Vistorias", allowedDependencies = {"comum", "linguagem", "plataforma"})
@BoundedContext(name = "Vistorias")
package br.pucminas.chave.vistorias;

import org.jmolecules.ddd.annotation.BoundedContext;
import org.springframework.modulith.ApplicationModule;
