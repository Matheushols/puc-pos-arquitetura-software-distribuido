-- Section 11.3: writes the cached balance only if its version is newer than the cached one.
-- KEYS[1] = saldo:{usuarioId}; ARGV = disponivel, pendente, versao, atualizadoEm, validade em segundos
local atual = tonumber(redis.call('HGET', KEYS[1], 'versao') or '-1')
if tonumber(ARGV[3]) > atual then
  redis.call('HSET', KEYS[1], 'disponivel', ARGV[1], 'pendente', ARGV[2], 'versao', ARGV[3], 'atualizadoEm', ARGV[4])
  redis.call('EXPIRE', KEYS[1], ARGV[5])
  return 1
end
return 0
