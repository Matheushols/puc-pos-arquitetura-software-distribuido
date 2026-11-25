<?php

declare(strict_types=1);

namespace Acervo\Tests;

use FilesystemIterator;
use RecursiveDirectoryIterator;
use RecursiveIteratorIterator;

/**
 * Isolated directory per test, removed afterwards.
 */
final class TemporaryDirectory
{
    private readonly string $path;

    public function __construct()
    {
        $this->path = sys_get_temp_dir() . '/acervo-test-' . bin2hex(random_bytes(6));
        mkdir($this->path, 0775, true);
    }

    public function path(): string
    {
        return $this->path;
    }

    public function remove(): void
    {
        if (!is_dir($this->path)) {
            return;
        }

        $items = new RecursiveIteratorIterator(
            new RecursiveDirectoryIterator($this->path, FilesystemIterator::SKIP_DOTS),
            RecursiveIteratorIterator::CHILD_FIRST,
        );

        foreach ($items as $item) {
            $item->isDir() ? rmdir($item->getPathname()) : unlink($item->getPathname());
        }

        rmdir($this->path);
    }
}
