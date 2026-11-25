<?php

declare(strict_types=1);

return [
    'app' => [
        'name' => 'Acervo',
        'description' => 'O acervo do Art Institute of Chicago, renderizado no servidor.',
    ],

    'api' => [
        'base_url' => 'https://api.artic.edu/api/v1',
        'user_agent' => 'Acervo MPA (projeto academico PUC)',
        'timeout_seconds' => 8,
    ],

    'cache' => [
        'directory' => __DIR__ . '/storage/cache',
        'ttl_seconds' => 600,
    ],

    'pagination' => [
        'per_page' => 12,
        'max_pages' => 40,
        'window' => 5,
    ],

    'search' => [
        'max_term_length' => 80,
    ],

    'home' => [
        'recent_limit' => 8,
        'featured_ids' => [27992, 28560, 111628, 6565, 16568, 20684, 28067],
    ],

    'departments' => [
        'Prints and Drawings',
        'Photography and Media',
        'Arts of Asia',
        'Textiles',
        'Applied Arts of Europe',
        'Architecture and Design',
        'Arts of the Americas',
        'Painting and Sculpture of Europe',
        'Arts of Greece, Rome, and Byzantium',
        'Contemporary Art',
        'Arts of Africa',
        'Modern Art',
    ],
];
