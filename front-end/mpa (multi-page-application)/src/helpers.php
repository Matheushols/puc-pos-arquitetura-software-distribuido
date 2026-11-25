<?php

declare(strict_types=1);

/**
 * Escapes a value for safe interpolation into HTML. Every template output goes through here.
 */
function e(string|int|float|null $value): string
{
    return htmlspecialchars((string) $value, ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8');
}
