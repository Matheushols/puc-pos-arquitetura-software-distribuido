<?php

declare(strict_types=1);

namespace Acervo\Tests;

use PHPUnit\Framework\TestCase;

final class HelpersTest extends TestCase
{
    public function testEscapesHtmlSpecialCharactersAndQuotes(): void
    {
        self::assertSame('&lt;a href=&quot;x&quot;&gt;O&#039;Keeffe &amp; cia&lt;/a&gt;', e('<a href="x">O\'Keeffe & cia</a>'));
    }

    public function testAcceptsNumbersAndNull(): void
    {
        self::assertSame('42', e(42));
        self::assertSame('', e(null));
    }

    public function testReplacesInvalidUtf8InsteadOfReturningEmpty(): void
    {
        self::assertNotSame('', e("abc\xFF"));
    }
}
