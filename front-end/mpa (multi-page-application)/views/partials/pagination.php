<?php
/**
 * @var \Acervo\Model\SearchResult $result
 * @var string $term
 * @var string|null $department
 * @var int $pageWindow
 */

// Every link carries the active filters, so the whole state lives in the URL.
$pageUrl = static fn (int $page): string => '/obras?' . http_build_query(
    array_filter(['q' => $term, 'departamento' => $department, 'pagina' => $page > 1 ? $page : null]),
    '',
    '&',
    PHP_QUERY_RFC3986,
);
?>
<?php if ($result->totalPages > 1): ?>
    <nav class="pagination" aria-label="Paginação">
        <?php if ($result->hasPrevious()): ?>
            <a class="pagination__step" href="<?= e($pageUrl($result->page - 1)) ?>" rel="prev">Anterior</a>
        <?php endif ?>

        <ol class="pagination__pages" role="list">
            <?php foreach ($result->pageWindow($pageWindow) as $page): ?>
                <li>
                    <?php if ($page === $result->page): ?>
                        <span class="pagination__page" aria-current="page"><?= $page ?></span>
                    <?php else: ?>
                        <a class="pagination__page" href="<?= e($pageUrl($page)) ?>" aria-label="Página <?= $page ?>"><?= $page ?></a>
                    <?php endif ?>
                </li>
            <?php endforeach ?>
        </ol>

        <?php if ($result->hasNext()): ?>
            <a class="pagination__step" href="<?= e($pageUrl($result->page + 1)) ?>" rel="next">Próxima</a>
        <?php endif ?>
    </nav>
<?php endif ?>
