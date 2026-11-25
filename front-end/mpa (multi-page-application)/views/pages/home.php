<?php
/**
 * @var \Acervo\Model\Artwork|null $featured
 * @var list<\Acervo\Model\Artwork> $recent
 * @var list<string> $departments
 */

$heroWidth = 1200;
?>
<h1 class="visually-hidden">Acervo do Art Institute of Chicago</h1>

<?php if ($featured !== null && $featured->imageUrl($heroWidth) !== null): ?>
    <section class="hero" aria-labelledby="destaque-titulo">
        <div class="container hero__inner">
            <a class="hero__mat" href="/obras/<?= e($featured->id) ?>">
                <span class="hero__frame" style="aspect-ratio: <?= e($featured->aspectRatio()) ?>;<?= $featured->placeholder !== null ? ' background-image: url(' . e($featured->placeholder) . ');' : '' ?>">
                    <img
                        src="<?= e($featured->imageUrl($heroWidth)) ?>"
                        alt="<?= e($featured->altText ?? $featured->title) ?>"
                        width="<?= $heroWidth ?>"
                        <?php if ($featured->heightFor($heroWidth) !== null): ?>height="<?= e($featured->heightFor($heroWidth)) ?>"<?php endif ?>
                        fetchpriority="high">
                </span>
            </a>
            <div class="hero__text">
                <p class="eyebrow">Obra do dia</p>
                <h2 class="hero__title" id="destaque-titulo"><?= e($featured->title) ?></h2>
                <?php if ($featured->caption() !== ''): ?>
                    <p class="hero__meta"><?= e($featured->caption()) ?></p>
                <?php endif ?>
                <a class="button" href="/obras/<?= e($featured->id) ?>">Ver a ficha completa</a>
            </div>
        </div>
    </section>
<?php endif ?>

<?= $this->partial('search-form', ['term' => '', 'department' => null, 'departments' => $departments]) ?>

<section class="container section" aria-labelledby="recentes-titulo">
    <div class="section__head">
        <h2 class="section__title" id="recentes-titulo">Entradas recentes</h2>
        <a href="/obras">Ver todo o acervo</a>
    </div>
    <?= $this->partial('artwork-grid', ['artworks' => $recent]) ?>
</section>
