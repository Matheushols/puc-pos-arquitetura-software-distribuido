<?php
/**
 * @var \Acervo\Model\Artwork $artwork
 */

$imageWidth = 1200;
$details = array_filter([
    'Artista' => $artwork->artistDisplay ?? $artwork->artist,
    'Data' => $artwork->date,
    'Origem' => $artwork->placeOfOrigin,
    'Técnica' => $artwork->medium,
    'Dimensões' => $artwork->dimensions,
    'Classificação' => $artwork->classification,
    'Estilo' => $artwork->style,
    'Departamento' => $artwork->department,
    'Crédito' => $artwork->creditLine,
    'Direitos' => $artwork->isPublicDomain ? 'Domínio público' : null,
]);
?>
<article class="container detail">
    <figure class="detail__media">
        <?php if ($artwork->imageUrl($imageWidth) !== null): ?>
            <span class="detail__frame" style="aspect-ratio: <?= e($artwork->aspectRatio()) ?>;<?= $artwork->placeholder !== null ? ' background-image: url(' . e($artwork->placeholder) . ');' : '' ?>">
                <img
                    src="<?= e($artwork->imageUrl($imageWidth)) ?>"
                    alt="<?= e($artwork->altText ?? $artwork->title) ?>"
                    width="<?= $imageWidth ?>"
                    <?php if ($artwork->heightFor($imageWidth) !== null): ?>height="<?= e($artwork->heightFor($imageWidth)) ?>"<?php endif ?>
                    fetchpriority="high">
            </span>
        <?php else: ?>
            <p class="detail__no-image">Reprodução indisponível para esta obra.</p>
        <?php endif ?>
    </figure>

    <div class="detail__info">
        <p class="eyebrow"><a href="/obras">Obras</a></p>
        <h1 class="detail__title"><?= e($artwork->title) ?></h1>
        <?php if ($artwork->caption() !== ''): ?>
            <p class="detail__caption"><?= e($artwork->caption()) ?></p>
        <?php endif ?>

        <?php foreach ($artwork->descriptionParagraphs as $paragraph): ?>
            <p class="detail__text"><?= e($paragraph) ?></p>
        <?php endforeach ?>

        <dl class="facts">
            <?php foreach ($details as $label => $value): ?>
                <div class="facts__row">
                    <dt><?= e($label) ?></dt>
                    <dd><?= e($value) ?></dd>
                </div>
            <?php endforeach ?>
        </dl>

        <?php if ($artwork->terms !== []): ?>
            <h2 class="detail__subtitle">Termos</h2>
            <ul class="tags" role="list">
                <?php foreach ($artwork->terms as $term): ?>
                    <li><a class="tag" href="/obras?q=<?= e(rawurlencode($term)) ?>"><?= e($term) ?></a></li>
                <?php endforeach ?>
            </ul>
        <?php endif ?>

        <p class="detail__source">
            <a href="https://www.artic.edu/artworks/<?= e($artwork->id) ?>">Ver no site do Art Institute of Chicago</a>
        </p>
    </div>
</article>
