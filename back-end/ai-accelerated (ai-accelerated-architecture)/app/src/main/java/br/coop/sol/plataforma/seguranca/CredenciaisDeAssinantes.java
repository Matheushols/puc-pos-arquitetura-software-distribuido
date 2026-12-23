package br.coop.sol.plataforma.seguranca;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Port implemented by the module that knows the subscribers. The login is the number of any of their units. */
public interface CredenciaisDeAssinantes {

    Optional<Credencial> daUnidade(String numeroUc);

    record Credencial(UUID assinanteId, String senhaHash, Set<String> unidades) {
    }
}
