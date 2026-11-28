const API_GITHUB = "https://api.github.com";
const TEMPO_LIMITE_MS = 10_000;

// GitHub rejects requests without a User-Agent; the value only needs to identify the client.
const CABECALHOS = {
  "User-Agent": "arquiteturas-frontend-build",
  Accept: "application/vnd.github+json",
};

function descreverFalha(resposta) {
  const atingiuLimite = resposta.headers.get("x-ratelimit-remaining") === "0";

  if (atingiuLimite) {
    return "limite de requisicoes por hora atingido";
  }

  return `resposta ${resposta.status}`;
}

async function buscarJson(caminho) {
  const resposta = await fetch(`${API_GITHUB}${caminho}`, {
    headers: CABECALHOS,
    signal: AbortSignal.timeout(TEMPO_LIMITE_MS),
  });

  if (!resposta.ok) {
    throw new Error(descreverFalha(resposta));
  }

  return resposta.json();
}

// A failed request degrades to missing data instead of an exception: a static build
// must not break because an external service is down at compile time.
async function tentarBuscar({ buscar, descricao, aoFalhar }) {
  try {
    return await buscar();
  } catch (erro) {
    aoFalhar(`GitHub indisponivel para ${descricao} (${erro.message}); seguindo sem esses dados.`);
    return null;
  }
}

async function buscarDataDoUltimoCommit({ repositorio, pasta }) {
  const filtro = new URLSearchParams({ path: pasta, per_page: "1" });
  const [ultimoCommit] = await buscarJson(`/repos/${repositorio}/commits?${filtro}`);

  return ultimoCommit?.commit.committer.date ?? null;
}

function montarDadosDaPasta({ repositorio, pasta, ultimoCommit }) {
  return {
    pasta,
    nomeCompleto: repositorio.full_name,
    descricao: repositorio.description,
    estrelas: repositorio.stargazers_count,
    forks: repositorio.forks_count,
    linguagem: repositorio.language,
    ultimoCommit,
    url: `${repositorio.html_url}/tree/${repositorio.default_branch}/${encodeURI(pasta)}`,
  };
}

// The whole series lives in one monorepo, so repository-wide numbers are fetched once
// and only the last commit date is fetched per project folder.
async function buscarDadosDaSerie({ repositorio, pastas, aoFalhar }) {
  const dadosDoRepositorio = await tentarBuscar({
    buscar: () => buscarJson(`/repos/${repositorio}`),
    descricao: repositorio,
    aoFalhar,
  });

  if (!dadosDoRepositorio) {
    return [];
  }

  return Promise.all(
    pastas.map(async (pasta) => {
      const ultimoCommit = await tentarBuscar({
        buscar: () => buscarDataDoUltimoCommit({ repositorio, pasta }),
        descricao: pasta,
        aoFalhar,
      });

      return montarDadosDaPasta({ repositorio: dadosDoRepositorio, pasta, ultimoCommit });
    }),
  );
}

module.exports = { buscarDadosDaSerie };
