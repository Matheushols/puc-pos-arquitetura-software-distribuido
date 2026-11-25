<?php
/**
 * @var string $appName
 * @var string|null $title
 * @var string $description
 * @var string|null $ogImage
 * @var string|null $nav
 * @var string $content
 */

$documentTitle = $title !== null ? $title . ' · ' . $appName : $appName . ' — Art Institute of Chicago';
$menu = ['home' => ['/', 'Início'], 'obras' => ['/obras', 'Obras'], 'sobre' => ['/sobre', 'Sobre']];
?>
<!doctype html>
<html lang="pt-BR">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><?= e($documentTitle) ?></title>
    <meta name="description" content="<?= e($description) ?>">
    <meta property="og:type" content="website">
    <meta property="og:site_name" content="<?= e($appName) ?>">
    <meta property="og:title" content="<?= e($title ?? $appName) ?>">
    <meta property="og:description" content="<?= e($description) ?>">
    <?php if ($ogImage !== null): ?>
        <meta property="og:image" content="<?= e($ogImage) ?>">
    <?php endif ?>
    <link rel="icon" href="/assets/img/favicon.svg" type="image/svg+xml">
    <link rel="preconnect" href="https://fonts.googleapis.com">
    <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
    <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Archivo:wdth,wght@62..125,400..800&display=swap">
    <link rel="stylesheet" href="/assets/css/style.css">
</head>
<body>
    <a class="skip-link" href="#conteudo">Pular para o conteúdo</a>

    <header class="site-header">
        <div class="container site-header__inner">
            <a class="brand" href="/"><?= e($appName) ?></a>
            <nav aria-label="Principal">
                <ul class="menu">
                    <?php foreach ($menu as $key => [$href, $label]): ?>
                        <li>
                            <a class="menu__link" href="<?= e($href) ?>"<?= $nav === $key ? ' aria-current="page"' : '' ?>><?= e($label) ?></a>
                        </li>
                    <?php endforeach ?>
                </ul>
            </nav>
        </div>
    </header>

    <main id="conteudo" tabindex="-1">
        <?= $content ?>
    </main>

    <footer class="site-footer">
        <div class="container site-footer__inner">
            <p>Dados e imagens: <a href="https://www.artic.edu">Art Institute of Chicago</a>, via API pública. Metadados sob CC0.</p>
            <p>Projeto acadêmico de arquitetura MPA (Multi Page Application). Renderizado no servidor, sem JavaScript.</p>
        </div>
    </footer>
</body>
</html>
