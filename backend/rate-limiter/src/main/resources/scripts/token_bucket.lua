-- KEYS[1]: rate_limit:bucket:{apiKeyId}
-- ARGV[1]: capacity (e.g. 20)
-- ARGV[2]: refill_rate_per_second (e.g. 1.6666666666666667)
-- ARGV[3]: ttl_seconds (e.g. 60)

local key = KEYS[1]
local capacity = tonumber(ARGV[1])
local refill_rate_per_second = tonumber(ARGV[2])
local ttl_seconds = tonumber(ARGV[3])

local now = redis.call('TIME')
local now_sec = tonumber(now[1])
local now_usec = tonumber(now[2])

local values = redis.call('HMGET', key, 'tokens', 'last_sec', 'last_usec')
local tokens = tonumber(values[1])
local last_sec = tonumber(values[2])
local last_usec = tonumber(values[3])

if tokens == nil or last_sec == nil or last_usec == nil then
    tokens = capacity
else
    local elapsed_micros = math.max(0, (now_sec - last_sec) * 1000000 + (now_usec - last_usec))
    local tokens_to_add = (elapsed_micros / 1000000.0) * refill_rate_per_second
    tokens = math.min(capacity, tokens + tokens_to_add)
end

if tokens >= 1.0 then
    tokens = tokens - 1.0
    redis.call('HSET', key, 'tokens', tostring(tokens), 'last_sec', now[1], 'last_usec', now[2])
    redis.call('EXPIRE', key, ttl_seconds)
    return {1, math.floor(tokens), 0}
end

redis.call('HSET', key, 'tokens', tostring(tokens), 'last_sec', now[1], 'last_usec', now[2])
redis.call('EXPIRE', key, ttl_seconds)

local missing_tokens = 1.0 - tokens
local retry_after = math.max(1, math.ceil(missing_tokens / refill_rate_per_second))
return {0, 0, retry_after}
