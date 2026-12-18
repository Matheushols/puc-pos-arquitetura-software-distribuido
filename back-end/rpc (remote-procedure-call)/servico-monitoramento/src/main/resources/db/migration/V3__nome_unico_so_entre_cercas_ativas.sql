-- Removed fences stay in the table, inactive, for history. A name is unique only among the active
-- fences, so the manager can recreate a fence with the name of one removed before.
ALTER TABLE cerca_rota DROP CONSTRAINT cerca_rota_nome_key;
ALTER TABLE cerca_area DROP CONSTRAINT cerca_area_nome_key;
CREATE UNIQUE INDEX cerca_rota_nome_ativa ON cerca_rota (nome) WHERE ativa;
CREATE UNIQUE INDEX cerca_area_nome_ativa ON cerca_area (nome) WHERE ativa;
