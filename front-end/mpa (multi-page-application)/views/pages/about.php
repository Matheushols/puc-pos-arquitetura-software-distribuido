<article class="container prose">
    <p class="eyebrow">Sobre</p>
    <h1>Uma aplicação MPA (Multi Page Application)</h1>

    <p class="lead">
        Cada página que você vê aqui foi montada inteira no servidor, em PHP, antes de chegar ao navegador.
        Não há JavaScript no cliente: links são links, filtros são formulários.
    </p>

    <h2>As três características da arquitetura</h2>
    <ol>
        <li><strong>O roteamento vive no servidor.</strong> A URL é resolvida em PHP antes de qualquer HTML existir.</li>
        <li><strong>Cada resposta é um documento completo.</strong> Título, metadados e conteúdo saem prontos do servidor.</li>
        <li><strong>A navegação é uma nova requisição.</strong> Cada clique carrega um novo documento; nada é interceptado.</li>
    </ol>

    <h2>Ciclo de uma requisição</h2>
    <ol>
        <li>O servidor web encaminha qualquer caminho para <code>public/index.php</code>, o front controller.</li>
        <li>O <code>Router</code> casa o caminho com o mapa de rotas e extrai o parâmetro <code>{id}</code>.</li>
        <li>O <code>GalleryController</code> valida a entrada: termo, página e departamento.</li>
        <li>O <code>ArtworkRepository</code> consulta o cache em disco e, se preciso, a API do museu.</li>
        <li>A <code>View</code> renderiza o template dentro do layout, escapando toda interpolação.</li>
        <li>O servidor devolve o HTML completo e não guarda nada sobre você.</li>
    </ol>

    <h2>Como comprovar</h2>
    <ul>
        <li>Abra o código-fonte de uma ficha de obra: o conteúdo já está no HTML.</li>
        <li>Desative o JavaScript do navegador: busca, filtro e paginação continuam funcionando.</li>
        <li>Na aba Rede, cada clique gera uma requisição do tipo <code>document</code>.</li>
        <li>Copie a URL de uma busca filtrada: o estado da interface mora nela.</li>
    </ul>

    <h2>O que se ganha e o que se paga</h2>
    <p>
        Ganha-se indexação por buscadores, conteúdo útil no primeiro byte, simplicidade operacional e resiliência.
        Paga-se com a recarga completa a cada navegação e com a carga de renderização no servidor — por isso o cache
        não é opcional. Para um catálogo público, de leitura predominante, é a escolha certa.
    </p>

    <p><a class="button" href="/obras">Explorar o acervo</a></p>
</article>
