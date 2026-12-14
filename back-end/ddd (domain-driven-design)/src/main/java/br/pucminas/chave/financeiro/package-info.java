/** Bounded context Financeiro (supporting subdomain): monthly charges, payments, transfers, deposit settlement. */
@ApplicationModule(displayName = "Financeiro", allowedDependencies = {"comum", "linguagem", "plataforma"})
@BoundedContext(name = "Financeiro")
package br.pucminas.chave.financeiro;

import org.jmolecules.ddd.annotation.BoundedContext;
import org.springframework.modulith.ApplicationModule;
