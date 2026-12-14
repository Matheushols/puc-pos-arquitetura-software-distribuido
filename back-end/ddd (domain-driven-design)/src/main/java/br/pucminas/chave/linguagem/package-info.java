/**
 * Published language (section 8): the events that cross context boundaries, with a documented format. They live
 * here, and not inside the producer, because the contexts listen to each other in both directions (Locação and
 * Financeiro, for example) and a module dependency cycle is refused by the module verification.
 */
@ApplicationModule(displayName = "Linguagem publicada", type = ApplicationModule.Type.OPEN,
        allowedDependencies = "comum")
package br.pucminas.chave.linguagem;

import org.springframework.modulith.ApplicationModule;
