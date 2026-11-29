import express, { type ErrorRequestHandler } from "express";
import { criarCache } from "./cache.js";
import { lerFiltro, nomeDoFeed, ParametroInvalido } from "./parametros.js";
import type { RespostaSismos } from "./tipos.js";
import { buscarSismos, FalhaNaOrigem } from "./usgs.js";

// The USGS regenerates its summary feeds every minute, so caching longer would serve stale data.
const cacheDoFeed = criarCache<RespostaSismos>(60_000);

const tratarErro: ErrorRequestHandler = (erro, _requisicao, resposta, _proximo) => {
  if (erro instanceof ParametroInvalido) {
    resposta.status(400).json({ erro: erro.message });
    return;
  }
  if (erro instanceof FalhaNaOrigem) {
    resposta.status(erro.esgotouTempo ? 504 : 502).json({ erro: erro.message });
    return;
  }
  console.error(erro);
  resposta.status(500).json({ erro: "falha interna" });
};

export function criarAplicacao() {
  const aplicacao = express();
  aplicacao.disable("x-powered-by");

  aplicacao.get("/saude", (_requisicao, resposta) => {
    resposta.json({ situacao: "ok" });
  });

  aplicacao.get("/api/sismos", async (requisicao, resposta) => {
    const filtro = lerFiltro(requisicao.query);
    const chave = nomeDoFeed(filtro);

    const emCache = cacheDoFeed.ler(chave);
    if (emCache) {
      resposta.set("X-Cache", "HIT").json(emCache);
      return;
    }

    const sismos = await buscarSismos(filtro);
    cacheDoFeed.guardar(chave, sismos);
    resposta.set("X-Cache", "MISS").json(sismos);
  });

  aplicacao.use((_requisicao, resposta) => {
    resposta.status(404).json({ erro: "rota nao encontrada" });
  });

  aplicacao.use(tratarErro);
  return aplicacao;
}
