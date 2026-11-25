<?php
/**
 * @var list<\Acervo\Model\Artwork> $artworks
 */

$imageWidth = 400;
?>
<ul class="grid" role="list">
    <?php foreach ($artworks as $artwork): ?>
        <li class="grid__item">
            <a class="work" href="/obras/<?= e($artwork->id) ?>">
                <span class="work__frame" style="aspect-ratio: <?= e($artwork->aspectRatio()) ?>;<?= $artwork->placeholder !== null ? ' background-image: url(' . e($artwork->placeholder) . ');' : '' ?>">
                    <?php if ($artwork->imageUrl($imageWidth) !== null): ?>
                        <img
                            src="<?= e($artwork->imageUrl($imageWidth)) ?>"
                            alt="<?= e($artwork->altText ?? $artwork->title) ?>"
                            width="<?= $imageWidth ?>"
                            <?php if ($artwork->heightFor($imageWidth) !== null): ?>height="<?= e($artwork->heightFor($imageWidth)) ?>"<?php endif ?>
                            loading="lazy"
                            decoding="async">
                    <?php endif ?>
                </span>
                <span class="work__title"><?= e($artwork->title) ?></span>
                <?php if ($artwork->caption() !== ''): ?>
                    <span class="work__meta"><?= e($artwork->caption()) ?></span>
                <?php endif ?>
            </a>
        </li>
    <?php endforeach ?>
</ul>
