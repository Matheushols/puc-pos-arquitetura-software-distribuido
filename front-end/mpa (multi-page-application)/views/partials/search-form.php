<?php
/**
 * @var string $term
 * @var string|null $department
 * @var list<string> $departments
 */
?>
<section class="search-band" aria-label="Busca no acervo">
    <form class="container search-form" action="/obras" method="GET" role="search">
        <div class="search-form__field search-form__field--term">
            <label for="q">Buscar</label>
            <input id="q" name="q" type="search" value="<?= e($term) ?>" maxlength="80" placeholder="Artista, título, técnica…">
        </div>
        <div class="search-form__field">
            <label for="departamento">Departamento</label>
            <select id="departamento" name="departamento">
                <option value="">Todos os departamentos</option>
                <?php foreach ($departments as $option): ?>
                    <option value="<?= e($option) ?>"<?= $option === $department ? ' selected' : '' ?>><?= e($option) ?></option>
                <?php endforeach ?>
            </select>
        </div>
        <button class="button" type="submit">Buscar</button>
    </form>
</section>
