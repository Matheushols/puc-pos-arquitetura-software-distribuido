<?php

declare(strict_types=1);

namespace Acervo\Model;

final readonly class SearchResult
{
    /**
     * @param list<Artwork> $artworks
     */
    public function __construct(
        public array $artworks,
        public int $total,
        public int $page,
        public int $totalPages,
    ) {
    }

    public function isEmpty(): bool
    {
        return $this->artworks === [];
    }

    public function hasPrevious(): bool
    {
        return $this->page > 1;
    }

    public function hasNext(): bool
    {
        return $this->page < $this->totalPages;
    }

    /**
     * Window of page numbers centered on the current one, without exceeding the bounds.
     *
     * @return list<int>
     */
    public function pageWindow(int $size): array
    {
        if ($this->totalPages < 1) {
            return [];
        }

        $size = min($size, $this->totalPages);
        $first = max(1, min($this->page - intdiv($size, 2), $this->totalPages - $size + 1));

        return range($first, $first + $size - 1);
    }
}
