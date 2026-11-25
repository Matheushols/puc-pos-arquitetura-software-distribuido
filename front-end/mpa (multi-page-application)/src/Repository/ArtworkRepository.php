<?php

declare(strict_types=1);

namespace Acervo\Repository;

use Acervo\Core\FileCache;
use Acervo\Http\ApiException;
use Acervo\Http\ArticClient;
use Acervo\Model\Artwork;
use Acervo\Model\SearchResult;

/**
 * Translates application parameters into API parameters and returns domain objects.
 */
final class ArtworkRepository
{
    private const LIST_FIELDS = 'id,title,artist_title,date_display,image_id,thumbnail';

    private const DETAIL_FIELDS = 'id,title,artist_title,artist_display,date_display,place_of_origin,'
        . 'medium_display,dimensions,credit_line,department_title,classification_title,style_title,'
        . 'is_public_domain,image_id,thumbnail,term_titles,description';

    private const HAS_IMAGE_FILTER = 'query[bool][must][0][exists][field]';

    private const DEPARTMENT_FILTER = 'query[bool][must][1][term][department_title.keyword]';

    public function __construct(
        private readonly ArticClient $client,
        private readonly FileCache $cache,
        private readonly int $perPage,
        private readonly int $maxPages,
    ) {
    }

    /**
     * @throws ApiException
     */
    public function search(string $term, ?string $department, int $page): SearchResult
    {
        $params = [
            'page' => $page,
            'limit' => $this->perPage,
            'fields' => self::LIST_FIELDS,
            self::HAS_IMAGE_FILTER => 'image_id',
        ];

        if ($term !== '') {
            $params['q'] = $term;
        }

        if ($department !== null) {
            $params[self::DEPARTMENT_FILTER] = $department;
        }

        $payload = $this->fetch('artworks/search', $params);
        $pagination = is_array($payload['pagination'] ?? null) ? $payload['pagination'] : [];

        return new SearchResult(
            artworks: $this->toArtworks($payload['data'] ?? []),
            total: (int) ($pagination['total'] ?? 0),
            page: $page,
            totalPages: min((int) ($pagination['total_pages'] ?? 0), $this->maxPages),
        );
    }

    /**
     * Most recently added artworks in the collection, among those with an image.
     *
     * @return list<Artwork>
     * @throws ApiException
     */
    public function recent(int $limit): array
    {
        $payload = $this->fetch('artworks/search', [
            'limit' => $limit,
            'fields' => self::LIST_FIELDS,
            self::HAS_IMAGE_FILTER => 'image_id',
            'sort[id][order]' => 'desc',
        ]);

        return $this->toArtworks($payload['data'] ?? []);
    }

    /**
     * @throws ApiException when the API is unavailable
     */
    public function find(int $id): ?Artwork
    {
        try {
            $payload = $this->fetch('artworks/' . $id, ['fields' => self::DETAIL_FIELDS]);
        } catch (ApiException $exception) {
            if ($exception->isNotFound()) {
                return null;
            }

            throw $exception;
        }

        return is_array($payload['data'] ?? null) ? Artwork::fromApi($payload['data']) : null;
    }

    /**
     * @param array<string, string|int> $params
     * @return array<string, mixed>
     * @throws ApiException
     */
    private function fetch(string $path, array $params): array
    {
        $url = $this->client->url($path, $params);
        $cached = $this->cache->get($url);
        $json = $cached ?? $this->client->get($url);
        $payload = json_decode($json, true);

        if (!is_array($payload)) {
            throw ApiException::invalidPayload($url);
        }

        if ($cached === null) {
            $this->cache->set($url, $json);
        }

        return $payload;
    }

    /**
     * @return list<Artwork>
     */
    private function toArtworks(mixed $items): array
    {
        if (!is_array($items)) {
            return [];
        }

        return array_values(array_map(
            static fn (array $item): Artwork => Artwork::fromApi($item),
            array_filter($items, 'is_array'),
        ));
    }
}
