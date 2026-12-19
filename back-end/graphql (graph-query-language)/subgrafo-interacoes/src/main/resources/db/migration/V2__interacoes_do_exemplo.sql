-- 36 other buyers had already favorited the HB20 of section 18 (an_7Hq2). With Larissa, they are 37.
INSERT INTO favorito (comprador_id, anuncio_id, preco_quando_favoritou, criado_em)
SELECT ('20000000-0000-4000-8000-' || lpad(n::text, 12, '0'))::uuid,
       '00000000-0000-0000-0000-0000001a80a6', 68900, now() - n * interval '1 hour'
FROM generate_series(1, 36) AS n;

INSERT INTO pergunta (id, anuncio_id, comprador_id, texto, resposta, criada_em) VALUES
    ('30000000-0000-4000-8000-000000000001', '00000000-0000-0000-0000-0000001a80a6',
     '20000000-0000-4000-8000-000000000001', 'Aceita troca por carro de menor valor?',
     'Aceitamos, com avaliação na loja.', now() - interval '20 hours'),
    ('30000000-0000-4000-8000-000000000002', '00000000-0000-0000-0000-0000001a80a6',
     '20000000-0000-4000-8000-000000000002', 'As revisões foram feitas na concessionária?',
     'Sim, todas, e o manual está carimbado.', now() - interval '8 hours'),
    ('30000000-0000-4000-8000-000000000003', '00000000-0000-0000-0000-0000001a80a6',
     '20000000-0000-4000-8000-000000000003', 'Os pneus são novos?', NULL, now() - interval '1 hour');
