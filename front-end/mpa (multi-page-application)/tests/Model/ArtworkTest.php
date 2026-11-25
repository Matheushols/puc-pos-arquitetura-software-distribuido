<?php

declare(strict_types=1);

namespace Acervo\Tests\Model;

use Acervo\Model\Artwork;
use PHPUnit\Framework\TestCase;

final class ArtworkTest extends TestCase
{
    private const LQIP = 'data:image/gif;base64,R0lGODlhBQAFAPQAAEZcaFFfdVtvbFp1dmd5d2t9eHJ+';

    public function testMapsApiFields(): void
    {
        $artwork = Artwork::fromApi([
            'id' => 27992,
            'title' => 'A Sunday on La Grande Jatte — 1884',
            'artist_title' => 'Georges Seurat',
            'date_display' => '1884–86',
            'image_id' => '2d484387-2509-5e8e-2c43-22f9981972eb',
            'thumbnail' => ['width' => 3000, 'height' => 2016, 'alt_text' => 'Pintura pontilhista', 'lqip' => self::LQIP],
            'department_title' => 'Painting and Sculpture of Europe',
            'is_public_domain' => true,
            'term_titles' => ['pointillism', '', 'leisure'],
        ]);

        self::assertSame(27992, $artwork->id);
        self::assertSame('Georges Seurat', $artwork->artist);
        self::assertSame('Pintura pontilhista', $artwork->altText);
        self::assertSame(self::LQIP, $artwork->placeholder);
        self::assertSame('Painting and Sculpture of Europe', $artwork->department);
        self::assertTrue($artwork->isPublicDomain);
        self::assertSame(['pointillism', 'leisure'], $artwork->terms);
    }

    public function testNormalizesMissingAndBlankValues(): void
    {
        $artwork = Artwork::fromApi(['id' => 1, 'title' => '   ', 'artist_title' => null, 'thumbnail' => null]);

        self::assertSame('Sem título', $artwork->title);
        self::assertNull($artwork->artist);
        self::assertNull($artwork->width);
        self::assertSame([], $artwork->terms);
        self::assertSame('', $artwork->caption());
    }

    public function testCollapsesWhitespaceInText(): void
    {
        $artwork = Artwork::fromApi(['id' => 1, 'title' => "  Water\n   Lilies  "]);

        self::assertSame('Water Lilies', $artwork->title);
    }

    public function testBuildsIiifImageUrlForRequestedWidth(): void
    {
        $artwork = Artwork::fromApi(['id' => 1, 'image_id' => 'abc-123']);

        self::assertSame('https://www.artic.edu/iiif/2/abc-123/full/400,/0/default.jpg', $artwork->imageUrl(400));
    }

    public function testHasNoImageUrlWithoutImageId(): void
    {
        self::assertNull(Artwork::fromApi(['id' => 1])->imageUrl(400));
    }

    public function testComputesProportionsFromThumbnail(): void
    {
        $artwork = Artwork::fromApi(['id' => 1, 'thumbnail' => ['width' => 4000, 'height' => 2000]]);

        self::assertSame('4000 / 2000', $artwork->aspectRatio());
        self::assertSame(200, $artwork->heightFor(400));
    }

    public function testFallsBackToDefaultProportionWithoutDimensions(): void
    {
        $artwork = Artwork::fromApi(['id' => 1, 'thumbnail' => ['width' => 0, 'height' => 'x']]);

        self::assertSame('4 / 5', $artwork->aspectRatio());
        self::assertNull($artwork->heightFor(400));
    }

    public function testRejectsPlaceholderThatIsNotABase64Image(): void
    {
        $artwork = Artwork::fromApi(['id' => 1, 'thumbnail' => ['lqip' => "data:image/gif;base64,AA==); background:url(javascript:x"]]);

        self::assertNull($artwork->placeholder);
    }

    public function testStripsHtmlFromDescriptionKeepingParagraphs(): void
    {
        $artwork = Artwork::fromApi([
            'id' => 1,
            'description' => '<p>Primeiro <em>parágrafo</em> &amp; mais.</p><p><script>alert(1)</script>Segundo.</p>',
        ]);

        self::assertSame(['Primeiro parágrafo & mais.', 'alert(1)Segundo.'], $artwork->descriptionParagraphs);
    }

    public function testCaptionJoinsArtistAndDate(): void
    {
        $artwork = Artwork::fromApi(['id' => 1, 'artist_title' => 'Claude Monet', 'date_display' => '1906']);

        self::assertSame('Claude Monet, 1906', $artwork->caption());
    }
}
