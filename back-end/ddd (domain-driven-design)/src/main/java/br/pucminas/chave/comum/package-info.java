/**
 * Shared kernel (section 8): small and stable value objects shared by agreement between all contexts. Changing
 * it means agreeing with every context, so it is kept minimal.
 */
@ApplicationModule(displayName = "Núcleo compartilhado", type = ApplicationModule.Type.OPEN)
package br.pucminas.chave.comum;

import org.springframework.modulith.ApplicationModule;
