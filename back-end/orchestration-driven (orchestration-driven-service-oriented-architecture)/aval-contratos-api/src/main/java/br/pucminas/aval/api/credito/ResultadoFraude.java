package br.pucminas.aval.api.credito;

import java.util.List;

public record ResultadoFraude(NivelRisco nivel, List<String> motivos) {
}
