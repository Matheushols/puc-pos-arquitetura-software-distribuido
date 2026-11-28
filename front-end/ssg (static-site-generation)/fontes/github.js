const API_GITHUB = "https://api.github.com";

// GitHub rejects requests without a User-Agent; the value only needs to identify the client.
const CABECALHOS = {
  "User-Agent": "arquiteturas-frontend-build",
  Accept: "application/vnd.github+json",
};

async function buscarJson(caminho) {
  const resposta = await fetch(`${API_GITHUB}${caminho}`, { headers: CABECALHOS });

  if (!resposta.ok) {
    return null;
  }

  return resposta.json();
}

function buscarRepositorio(repositorio) {
  return buscarJson(`/repos/${repositorio}`);
}

async function buscarDataDoUltimoCommit({ repositorio, pasta }) {
  const filtro = new URLSearchParams({ path: pasta, per_page: "1" });
  const commits = await buscarJson(`/repos/${repositorio}/commits?${filtro}`);
  const [ultimoCommit] = commits ?? [];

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
async function buscarDadosDaSerie({ repositorio, pastas }) {
  const dadosDoRepositorio = await buscarRepositorio(repositorio);

  if (!dadosDoRepositorio) {
    return [];
  }

  return Promise.all(
    pastas.map(async (pasta) => {
      const ultimoCommit = await buscarDataDoUltimoCommit({ repositorio, pasta });
      return montarDadosDaPasta({ repositorio: dadosDoRepositorio, pasta, ultimoCommit });
    }),
  );
}

module.exports = { buscarDadosDaSerie };
