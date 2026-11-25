<?php

declare(strict_types=1);

namespace Acervo\Tests\Model;

use Acervo\Model\SearchResult;
use PHPUnit\Framework\Attributes\DataProvider;
use PHPUnit\Framework\TestCase;

final class SearchResultTest extends TestCase
{
    /**
     * @return iterable<string, array{int, int, int, list<int>}>
     */
    public static function windows(): iterable
    {
        yield 'first page' => [1, 40, 5, [1, 2, 3, 4, 5]];
        yield 'middle page' => [10, 40, 5, [8, 9, 10, 11, 12]];
        yield 'last page' => [40, 40, 5, [36, 37, 38, 39, 40]];
        yield 'near the end' => [39, 40, 5, [36, 37, 38, 39, 40]];
        yield 'fewer pages than window' => [2, 3, 5, [1, 2, 3]];
        yield 'single page' => [1, 1, 5, [1]];
        yield 'no pages' => [1, 0, 5, []];
    }

    /**
     * @param list<int> $expected
     */
    #[DataProvider('windows')]
    public function testPageWindowStaysCenteredAndWithinBounds(int $page, int $totalPages, int $size, array $expected): void
    {
        $result = new SearchResult([], 0, $page, $totalPages);

        self::assertSame($expected, $result->pageWindow($size));
    }

    public function testNavigationFlags(): void
    {
        $first = new SearchResult([], 100, 1, 3);
        $last = new SearchResult([], 100, 3, 3);

        self::assertFalse($first->hasPrevious());
        self::assertTrue($first->hasNext());
        self::assertTrue($last->hasPrevious());
        self::assertFalse($last->hasNext());
    }

    public function testIsEmptyWithoutArtworks(): void
    {
        self::assertTrue((new SearchResult([], 0, 1, 0))->isEmpty());
    }
}
