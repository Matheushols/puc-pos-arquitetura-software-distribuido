-- Section 20.6: the sample users and the two rooms of section 16. The users are created without a password:
-- on the first start each one receives SENHA_INICIAL, hashed with BCrypt, so no secret lives in the repository.
-- The patients of section 16 are created by the Java migration V4, because their name and CPF are encrypted
-- with the application key.

INSERT INTO usuario (id, login, nome, perfil) VALUES
    ('00000000-0000-0000-0000-000000000001', 'recepcao',    'Recepção',             'RECEPCAO'),
    ('00000000-0000-0000-0000-000000000002', 'enfermeiro',  'Enf. Paula',           'ENFERMEIRO'),
    ('00000000-0000-0000-0000-000000000003', 'helena',      'Dra. Helena',          'MEDICO'),
    ('00000000-0000-0000-0000-000000000004', 'otavio',      'Dr. Otávio',           'MEDICO'),
    ('00000000-0000-0000-0000-000000000005', 'coordenador', 'Coord. Marta',         'COORDENADOR'),
    ('00000000-0000-0000-0000-000000000006', 'tv',          'TV da sala de espera', 'TV');

INSERT INTO consultorio (id, nome, estado) VALUES
    ('00000000-0000-0000-0000-0000000000c1', 'Consultório 1', 'LIVRE'),
    ('00000000-0000-0000-0000-0000000000c2', 'Consultório 2', 'LIVRE');
