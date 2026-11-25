<?php

declare(strict_types=1);

namespace Acervo\Tests;

use Acervo\Core\FileCache;
use Acervo\Http\ArticClient;
use Acervo\Repository\ArtworkRepository;
use Acervo\Tests\Http\ArticClientTest;

/**
 * Offline API double: responses are primed into the cache under the exact URL
 * the repository is expected to request. The client points to a closed local
 * port, so any URL that was not primed fails with ApiException.
 */
final class ApiFixture
{
    public const PER_PAGE = 12;

    public const MAX_PAGES = 40;

    public readonly ArticClient $client;

    public readonly FileCache $cache;

    public readonly ArtworkRepository $repository;

    public function __construct(TemporaryDirectory $directory)
    {
        $this->client = new ArticClient(ArticClientTest::UNREACHABLE_URL, 'teste', 2);
        $this->cache = new FileCache($directory->path(), 600);
        $this->repository = new ArtworkRepository($this->client, $this->cache, self::PER_PAGE, self::MAX_PAGES);
    }

    /**
     * @param array<string, string|int> $params
     * @param array<string, mixed> $payload
     */
    public function prime(string $path, array $params, array $payload): void
    {
        $this->cache->set($this->client->url($path, $params), json_encode($payload, JSON_THROW_ON_ERROR));
    }

    /**
     * @param list<array<string, mixed>> $items
     */
    public function primeSearch(string $term, ?string $department, int $page, array $items, int $total, int $totalPages): void
    {
        $params = [
            'page' => $page,
            'limit' => self::PER_PAGE,
            'fields' => 'id,title,artist_title,date_display,image_id,thumbnail',
            'query[bool][must][0][exists][field]' => 'image_id',
        ];

        if ($term !== '') {
            $params['q'] = $term;
        }

        if ($department !== null) {
            $params['query[bool][must][1][term][department_title.keyword]'] = $department;
        }

        $this->prime('artworks/search', $params, [
            'pagination' => ['total' => $total, 'total_pages' => $totalPages, 'current_page' => $page],
            'data' => $items,
        ]);
    }

    /**
     * @param list<array<string, mixed>> $items
     */
    public function primeRecent(int $limit, array $items): void
    {
        $this->prime('artworks/search', [
            'limit' => $limit,
            'fields' => 'id,title,artist_title,date_display,image_id,thumbnail',
            'query[bool][must][0][exists][field]' => 'image_id',
            'sort[id][order]' => 'desc',
        ], ['data' => $items]);
    }

    /**
     * @param array<string, mixed> $artwork
     */
    public function primeArtwork(array $artwork): void
    {
        $this->prime('artworks/' . $artwork['id'], [
            'fields' => 'id,title,artist_title,artist_display,date_display,place_of_origin,'
                . 'medium_display,dimensions,credit_line,department_title,classification_title,style_title,'
                . 'is_public_domain,image_id,thumbnail,term_titles,description',
        ], ['data' => $artwork]);
    }

    /**
     * @return array<string, mixed>
     */
    public static function artwork(int $id, string $title = 'Water Lilies'): array
    {
        return [
            'id' => $id,
            'title' => $title,
            'artist_title' => 'Claude Monet',
            'date_display' => '1906',
            'image_id' => 'img-' . $id,
            'thumbnail' => ['width' => 4000, 'height' => 4063, 'alt_text' => 'Lírios na água'],
        ];
    }
}
