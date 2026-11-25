<?php

declare(strict_types=1);

namespace Acervo\Core;

use RuntimeException;

/**
 * Renderiza uma página dentro do layout e devolve o documento HTML completo.
 */
final class View
{
    /**
     * @param array<string, mixed> $shared variáveis disponíveis em todo template
     */
    public function __construct(
        private readonly string $directory,
        private readonly array $shared = [],
    ) {
    }

    /**
     * @param array<string, mixed> $data
     */
    public function render(string $page, array $data = []): string
    {
        $data = [...$this->shared, ...$data];
        $content = $this->capture('pages/' . $page, $data);

        return $this->capture('layout', [...$data, 'content' => $content]);
    }

    /**
     * @param array<string, mixed> $data
     */
    public function partial(string $name, array $data = []): string
    {
        return $this->capture('partials/' . $name, [...$this->shared, ...$data]);
    }

    /**
     * @param array<string, mixed> $data
     */
    private function capture(string $template, array $data): string
    {
        $file = $this->directory . '/' . $template . '.php';

        if (!is_file($file)) {
            throw new RuntimeException('Template não encontrado: ' . $template);
        }

        return (function (string $__file, array $__data): string {
            extract($__data, EXTR_SKIP);
            ob_start();

            try {
                include $__file;
            } finally {
                $output = (string) ob_get_clean();
            }

            return $output;
        })($file, $data);
    }
}
