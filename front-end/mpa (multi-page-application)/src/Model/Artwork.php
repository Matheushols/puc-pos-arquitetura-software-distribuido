<?php

declare(strict_types=1);

namespace Acervo\Model;

/**
 * Normalized collection artwork: the view never touches the raw API JSON.
 */
final readonly class Artwork
{
    private const IIIF_BASE_URL = 'https://www.artic.edu/iiif/2';

    /**
     * @param list<string> $terms
     * @param list<string> $descriptionParagraphs
     */
    public function __construct(
        public int $id,
        public string $title,
        public ?string $artist,
        public ?string $date,
        public ?string $imageId,
        public ?string $altText,
        public ?string $placeholder,
        public ?int $width,
        public ?int $height,
        public ?string $artistDisplay = null,
        public ?string $placeOfOrigin = null,
        public ?string $medium = null,
        public ?string $dimensions = null,
        public ?string $creditLine = null,
        public ?string $department = null,
        public ?string $classification = null,
        public ?string $style = null,
        public bool $isPublicDomain = false,
        public array $terms = [],
        public array $descriptionParagraphs = [],
    ) {
    }

    /**
     * @param array<string, mixed> $data
     */
    public static function fromApi(array $data): self
    {
        $thumbnail = is_array($data['thumbnail'] ?? null) ? $data['thumbnail'] : [];

        return new self(
            id: (int) ($data['id'] ?? 0),
            title: self::text($data['title'] ?? null) ?? 'Sem título',
            artist: self::text($data['artist_title'] ?? null),
            date: self::text($data['date_display'] ?? null),
            imageId: self::text($data['image_id'] ?? null),
            altText: self::text($thumbnail['alt_text'] ?? null),
            placeholder: self::placeholder($thumbnail['lqip'] ?? null),
            width: self::positiveInt($thumbnail['width'] ?? null),
            height: self::positiveInt($thumbnail['height'] ?? null),
            artistDisplay: self::text($data['artist_display'] ?? null),
            placeOfOrigin: self::text($data['place_of_origin'] ?? null),
            medium: self::text($data['medium_display'] ?? null),
            dimensions: self::text($data['dimensions'] ?? null),
            creditLine: self::text($data['credit_line'] ?? null),
            department: self::text($data['department_title'] ?? null),
            classification: self::text($data['classification_title'] ?? null),
            style: self::text($data['style_title'] ?? null),
            isPublicDomain: ($data['is_public_domain'] ?? false) === true,
            terms: self::textList($data['term_titles'] ?? []),
            descriptionParagraphs: self::paragraphs($data['description'] ?? null),
        );
    }

    /**
     * Requests the exact width from the IIIF server instead of resizing in CSS.
     */
    public function imageUrl(int $width): ?string
    {
        if ($this->imageId === null) {
            return null;
        }

        return sprintf('%s/%s/full/%d,/0/default.jpg', self::IIIF_BASE_URL, rawurlencode($this->imageId), $width);
    }

    public function aspectRatio(): string
    {
        return $this->width !== null && $this->height !== null
            ? $this->width . ' / ' . $this->height
            : '4 / 5';
    }

    public function heightFor(int $width): ?int
    {
        return $this->width !== null && $this->height !== null
            ? (int) round($width * $this->height / $this->width)
            : null;
    }

    public function caption(): string
    {
        return implode(', ', array_filter([$this->artist, $this->date]));
    }

    private static function text(mixed $value): ?string
    {
        if (!is_string($value)) {
            return null;
        }

        $value = trim(preg_replace('/\s+/u', ' ', $value) ?? '');

        return $value === '' ? null : $value;
    }

    /**
     * @return list<string>
     */
    private static function textList(mixed $values): array
    {
        if (!is_array($values)) {
            return [];
        }

        return array_values(array_filter(array_map(self::text(...), $values)));
    }

    private static function positiveInt(mixed $value): ?int
    {
        return is_int($value) && $value > 0 ? $value : null;
    }

    /**
     * Only accepts the embedded thumbnail if it is a base64 image, since it ends up in CSS.
     */
    private static function placeholder(mixed $value): ?string
    {
        return is_string($value) && preg_match('#^data:image/(gif|png|jpeg);base64,[A-Za-z0-9+/=]+$#', $value) === 1
            ? $value
            : null;
    }

    /**
     * The description field arrives as HTML: tags are stripped and paragraphs preserved.
     *
     * @return list<string>
     */
    private static function paragraphs(mixed $html): array
    {
        if (!is_string($html)) {
            return [];
        }

        $text = strip_tags(preg_replace('#</p>|<br\s*/?>#i', "\n", $html) ?? '');
        $text = html_entity_decode($text, ENT_QUOTES | ENT_HTML5, 'UTF-8');

        return self::textList(explode("\n", $text));
    }
}
