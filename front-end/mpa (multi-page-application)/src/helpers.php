<?php

declare(strict_types=1);

/**
 * Escapa um valor para interpolação segura em HTML. Toda saída de template passa por aqui.
 */
function e(string|int|float|null $value): string
{
    return htmlspecialchars((string) $value, ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8');
}
