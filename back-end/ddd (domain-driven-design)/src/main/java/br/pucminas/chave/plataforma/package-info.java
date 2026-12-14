/**
 * Technical services used by every context: clock, security, error translation, migrations, encryption,
 * webhook signatures and e-mail. It knows no context, so no context can create a cycle through it.
 */
@ApplicationModule(displayName = "Plataforma", type = ApplicationModule.Type.OPEN, allowedDependencies = "comum")
package br.pucminas.chave.plataforma;

import org.springframework.modulith.ApplicationModule;
