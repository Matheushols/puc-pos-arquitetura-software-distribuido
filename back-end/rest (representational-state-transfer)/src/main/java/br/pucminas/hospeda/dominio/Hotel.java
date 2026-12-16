package br.pucminas.hospeda.dominio;

import java.math.BigDecimal;
import java.time.ZoneId;

public record Hotel(String id, String nome, String cidade, String uf, ZoneId fuso, BigDecimal taxaServicoPct,
                    int diasCancelamentoGratis) {
}
