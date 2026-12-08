-- Writes a month ranking computed from the database, unless someone already did it.
-- KEYS[1] = ranking:{aaaa-mm}; ARGV[1] = validade em segundos; then pairs of total, usuarioId.
-- A month without purchases keeps an empty marker member so it is not rebuilt on every read.
if redis.call('EXISTS', KEYS[1]) == 1 then
  return 0
end
redis.call('ZADD', KEYS[1], 0, '-')
for i = 2, #ARGV, 2 do
  redis.call('ZADD', KEYS[1], ARGV[i], ARGV[i + 1])
end
redis.call('EXPIRE', KEYS[1], ARGV[1])
return 1
