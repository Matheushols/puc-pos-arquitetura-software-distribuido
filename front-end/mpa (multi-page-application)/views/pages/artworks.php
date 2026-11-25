<?php
/**
 * @var string $title
 * @var string $term
 * @var string|null $department
 * @var list<string> $departments
 * @var \Acervo\Model\SearchResult $result
 * @var int $pageWindow
 */
?>
<?= $this->partial('search-form', ['term' => $term, 'department' => $department, 'departments' => $departments]) ?>

<section class="container section">
    <div class="section__head">
        <h1 class="section__title"><?= e($title) ?></h1>
        <p class="section__count">
            <?= e(number_format($result->total, 0, ',', '.')) ?> <?= $result->total === 1 ? 'obra' : 'obras' ?>
        </p>
    </div>

    <?php if ($department !== null || $term !== ''): ?>
        <ul class="filters" role="list" aria-label="Filtros aplicados">
            <?php if ($term !== ''): ?>
                <li class="filters__item">Termo: <?= e($term) ?></li>
            <?php endif ?>
            <?php if ($department !== null): ?>
                <li class="filters__item">Departamento: <?= e($department) ?></li>
            <?php endif ?>
            <li><a href="/obras">Limpar filtros</a></li>
        </ul>
    <?php endif ?>

    <?php if ($result->isEmpty()): ?>
        <div class="empty">
            <p>Nenhuma obra com imagem corresponde a essa busca.</p>
            <p>Tente um termo mais curto ou remova o filtro de departamento.</p>
        </div>
    <?php else: ?>
        <?= $this->partial('artwork-grid', ['artworks' => $result->artworks]) ?>
        <?= $this->partial('pagination', [
            'result' => $result,
            'term' => $term,
            'department' => $department,
            'pageWindow' => $pageWindow,
        ]) ?>
    <?php endif ?>
</section>
