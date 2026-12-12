-- Section 8.4 (RN06): two active bookings of the same professional never overlap, enforced by the database.
-- The range is closed at the start and open at the end, so 10:00-10:30 and 10:30-11:00 do not overlap.
CREATE EXTENSION IF NOT EXISTS btree_gist;

ALTER TABLE agendamento
  ADD CONSTRAINT agendamento_sem_sobreposicao
  EXCLUDE USING gist (
    profissional_id WITH =,
    tstzrange(inicio, fim, '[)') WITH &&
  )
  WHERE (status IN ('AGUARDANDO_SINAL', 'CONFIRMADO'));
