import type { Metadata } from "next";
import Link from "next/link";

import { metadadosPagina } from "@/lib/metadados";

import estilos from "./page.module.css";

export function generateMetadata(): Metadata {
  return metadadosPagina(
    "Sobre a arquitetura",
    "Como esta aplicação demonstra a renderização híbrida: servidor na primeira visita, cliente nas seguintes.",
  );
}

// No data and no runtime API: the whole page is prerendered at build time.
export default function PaginaSobre() {
  return (
    <article className={`container ${estilos.prosa}`}>
      <p className="eyebrow">Sobre</p>
      <h1>Uma aplicação com renderização híbrida (SSR)</h1>

      <p className={estilos.destaque}>
        A primeira visita chega pronta do servidor, com o conteúdo dentro do HTML. A partir daí o navegador
        assume a navegação e troca só a parte da tela que mudou, sem pedir outro documento.
      </p>

      <h2>As três características da arquitetura</h2>
      <ol>
        <li>
          <strong>Componentes de servidor são o padrão.</strong> Páginas, grade, ficha, formulário e paginação
          rodam só no servidor e não enviam JavaScript.
        </li>
        <li>
          <strong>A página chega em partes.</strong> Cabeçalho e estrutura saem primeiro; a grade e a ficha
          entram no lugar do esqueleto quando a API responde.
        </li>
        <li>
          <strong>O cliente assume depois da hidratação.</strong> Só as ilhas interativas são hidratadas, e os
          cliques seguintes buscam a descrição da árvore de componentes, não HTML nem JSON cru.
        </li>
      </ol>

      <h2>Ciclo de uma requisição</h2>
      <ol>
        <li>O servidor recebe a rota e devolve na hora o shell pré-renderizado: layout, menu e esqueleto.</li>
        <li>O componente de servidor lê e valida termo, departamento e página da query string.</li>
        <li>
          A camada de dados consulta o cache explícito e, se preciso, a API do museu. Como quem chama é o
          servidor, a falta de CORS da API não importa.
        </li>
        <li>O conteúdo é transmitido no mesmo documento e substitui o esqueleto.</li>
        <li>O navegador hidrata apenas o menu, o alternador de densidade e o visualizador de imagem.</li>
        <li>O próximo clique é resolvido pelo roteador no cliente.</li>
      </ol>

      <h2>Onde cada estado mora</h2>
      <ul>
        <li>
          <strong>Dados das obras:</strong> no servidor, no momento da renderização, com cache por tipo de dado.
        </li>
        <li>
          <strong>Busca, departamento e página:</strong> na query string, lida pelo servidor.
        </li>
        <li>
          <strong>Obra selecionada:</strong> no segmento <code>/obras/[id]</code>.
        </li>
        <li>
          <strong>Densidade da grade:</strong> no navegador, porque o servidor não precisa dela.
        </li>
      </ul>

      <h2>Como comprovar</h2>
      <ul>
        <li>Abra o código-fonte de uma ficha de obra: título, artista e técnica já estão no HTML.</li>
        <li>Na aba Rede, clique numa obra da grade: não aparece requisição do tipo documento.</li>
        <li>Desative o JavaScript: as páginas carregam e a busca continua funcionando, com recarga.</li>
        <li>Estrangule a rede: o cabeçalho e o esqueleto aparecem antes das obras.</li>
        <li>Recarregue a mesma ficha duas vezes: a segunda resposta vem do cache do servidor.</li>
      </ul>

      <h2>O que se ganha e o que se paga</h2>
      <p>
        Ganha-se indexação e fluidez ao mesmo tempo, menos JavaScript no cliente, streaming e acesso a APIs que
        o navegador não alcança. Paga-se com o retorno do servidor, um modelo mental mais difícil — o que roda
        onde, e o que atravessa a fronteira — e com detalhes como o status 200 de uma obra inexistente, que só
        é descoberta depois que a resposta já começou.
      </p>

      <p>
        <Link className="button" href="/obras">
          Explorar o acervo
        </Link>
      </p>
    </article>
  );
}
