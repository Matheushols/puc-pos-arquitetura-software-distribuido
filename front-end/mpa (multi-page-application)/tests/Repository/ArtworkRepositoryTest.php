<?php

declare(strict_types=1);

namespace Acervo\Tests\Repository;

use Acervo\Http\ApiException;
use Acervo\Tests\ApiFixture;
use Acervo\Tests\TemporaryDirectory;
use PHPUnit\Framework\TestCase;

final class ArtworkRepositoryTest extends TestCase
{
    private TemporaryDirectory $directory;

    private ApiFixture $api;

    protected function setUp(): void
    {
        $this->directory = new TemporaryDirectory();
        $this->api = new ApiFixture($this->directory);
    }

    protected function tearDown(): void
    {
        $this->directory->remove();
    }

    public function testSearchSendsTermDepartmentAndPageToApi(): void
    {
        $department = 'Painting and Sculpture of Europe';
        $this->api->primeSearch('monet', $department, 2, [ApiFixture::artwork(16568)], 2338, 195);

        $result = $this->api->repository->search('monet', $department, 2);

        self::assertSame(2338, $result->total);
        self::assertSame(2, $result->page);
        self::assertSame(16568, $result->artworks[0]->id);
    }

    public function testSearchOmitsEmptyTermAndMissingDepartment(): void
    {
        $this->api->primeSearch('', null, 1, [ApiFixture::artwork(1), ApiFixture::artwork(2)], 2, 1);

        $result = $this->api->repository->search('', null, 1);

        self::assertCount(2, $result->artworks);
    }

    public function testSearchCapsTotalPages(): void
    {
        $this->api->primeSearch('', null, 1, [ApiFixture::artwork(1)], 133375, 11115);

        self::assertSame(ApiFixture::MAX_PAGES, $this->api->repository->search('', null, 1)->totalPages);
    }

    public function testSearchIgnoresMalformedItems(): void
    {
        $this->api->primeSearch('', null, 1, [ApiFixture::artwork(1), 'lixo', null], 1, 1);

        self::assertCount(1, $this->api->repository->search('', null, 1)->artworks);
    }

    public function testRecentSortsByNewestId(): void
    {
        $this->api->primeRecent(8, [ApiFixture::artwork(287848), ApiFixture::artwork(287801)]);

        $recent = $this->api->repository->recent(8);

        self::assertSame([287848, 287801], array_map(static fn ($artwork) => $artwork->id, $recent));
    }

    public function testFindRequestsDetailFields(): void
    {
        $this->api->primeArtwork([...ApiFixture::artwork(27992, 'A Sunday on La Grande Jatte'), 'medium_display' => 'Oil on canvas']);

        $artwork = $this->api->repository->find(27992);

        self::assertSame('A Sunday on La Grande Jatte', $artwork?->title);
        self::assertSame('Oil on canvas', $artwork?->medium);
    }

    public function testFindReturnsNullWhenPayloadHasNoData(): void
    {
        $this->api->prime('artworks/5', ['fields' => $this->detailFields()], ['data' => null]);

        self::assertNull($this->api->repository->find(5));
    }

    public function testRejectsInvalidJson(): void
    {
        $this->api->cache->set($this->api->client->url('artworks/5', ['fields' => $this->detailFields()]), '{quebrado');

        $this->expectException(ApiException::class);

        $this->api->repository->find(5);
    }

    public function testPropagatesUnavailableApi(): void
    {
        $this->expectException(ApiException::class);

        $this->api->repository->search('nao-esta-no-cache', null, 1);
    }

    private function detailFields(): string
    {
        return 'id,title,artist_title,artist_display,date_display,place_of_origin,'
            . 'medium_display,dimensions,credit_line,department_title,classification_title,style_title,'
            . 'is_public_domain,image_id,thumbnail,term_titles,description';
    }
}
