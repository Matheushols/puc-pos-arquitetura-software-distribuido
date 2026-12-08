-- Section 11: adds a confirmed purchase to the month ranking, but only to a ranking that exists.
-- A missing ranking is rebuilt from the database on the next read, so an increment alone never creates a partial one.
-- KEYS[1] = ranking:{aaaa-mm}; ARGV = valor, usuarioId
if redis.call('EXISTS', KEYS[1]) == 1 then
  redis.call('ZINCRBY', KEYS[1], ARGV[1], ARGV[2])
  return 1
end
return 0
