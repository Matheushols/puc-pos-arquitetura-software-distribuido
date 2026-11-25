<?php

declare(strict_types=1);

namespace Acervo\Core;

/**
 * Disk cache with time-based expiration. Avoids repeating identical API calls,
 * since in an MPA the server pays the cost of every navigation.
 */
final class FileCache
{
    public function __construct(
        private readonly string $directory,
        private readonly int $ttlSeconds,
    ) {
    }

    public function get(string $key): ?string
    {
        $file = $this->pathFor($key);

        if (!is_file($file) || filemtime($file) + $this->ttlSeconds < time()) {
            return null;
        }

        $contents = @file_get_contents($file);

        return $contents === false ? null : $contents;
    }

    /**
     * Atomic write: writes to a temporary file and renames it, so a concurrent
     * request never reads half-written content.
     */
    public function set(string $key, string $value): void
    {
        if (!is_dir($this->directory) && !@mkdir($this->directory, 0775, true) && !is_dir($this->directory)) {
            return;
        }

        $temporary = @tempnam($this->directory, 'tmp');

        if ($temporary === false) {
            return;
        }

        if (@file_put_contents($temporary, $value) === false || !@rename($temporary, $this->pathFor($key))) {
            @unlink($temporary);
        }
    }

    private function pathFor(string $key): string
    {
        return $this->directory . '/' . hash('sha256', $key) . '.json';
    }
}
