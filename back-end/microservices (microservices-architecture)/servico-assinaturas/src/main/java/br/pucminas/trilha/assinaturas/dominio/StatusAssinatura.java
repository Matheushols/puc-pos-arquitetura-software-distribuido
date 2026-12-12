package br.pucminas.trilha.assinaturas.dominio;

/**
 * Section 15.1. PENDENTE waits for the first charge; RECUSADA means it was refused. ENCERRADA is a cancelled
 * subscription whose paid period ended.
 */
public enum StatusAssinatura { PENDENTE, RECUSADA, ATIVA, EM_ATRASO, SUSPENSA, CANCELADA, ENCERRADA, REEMBOLSADA }
