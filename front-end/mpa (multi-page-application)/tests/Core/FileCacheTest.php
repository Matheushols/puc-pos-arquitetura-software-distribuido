<?php

declare(strict_types=1);

namespace Acervo\Tests\Core;

use Acervo\Core\FileCache;
use Acervo\Tests\TemporaryDirectory;
use PHPUnit\Framework\TestCase;

final class FileCacheTest extends TestCase
{
    private TemporaryDirectory $directory;

    protected function setUp(): void
    {
        $this->directory = new TemporaryDirectory();
    }

    protected function tearDown(): void
    {
        $this->directory->remove();
    }

    public function testReturnsNullOnMiss(): void
    {
        $cache = new FileCache($this->directory->path(), 60);

        self::assertNull($cache->get('https://exemplo/inexistente'));
    }

    public function testReturnsStoredValue(): void
    {
        $cache = new FileCache($this->directory->path(), 60);

        $cache->set('chave', '{"ok":true}');

        self::assertSame('{"ok":true}', $cache->get('chave'));
    }

    public function testOverwritesExistingEntry(): void
    {
        $cache = new FileCache($this->directory->path(), 60);

        $cache->set('chave', 'primeiro');
        $cache->set('chave', 'segundo');

        self::assertSame('segundo', $cache->get('chave'));
    }

    public function testExpiresEntriesOlderThanTtl(): void
    {
        $cache = new FileCache($this->directory->path(), 60);
        $cache->set('chave', 'valor');

        foreach (glob($this->directory->path() . '/*.json') ?: [] as $file) {
            touch($file, time() - 61);
        }
        clearstatcache();

        self::assertNull($cache->get('chave'));
    }

    public function testCreatesMissingDirectory(): void
    {
        $nested = $this->directory->path() . '/a/b';
        $cache = new FileCache($nested, 60);

        $cache->set('chave', 'valor');

        self::assertSame('valor', $cache->get('chave'));
    }

    public function testLeavesNoTemporaryFilesBehind(): void
    {
        $cache = new FileCache($this->directory->path(), 60);

        $cache->set('chave', 'valor');

        self::assertCount(1, glob($this->directory->path() . '/*') ?: []);
    }
}
