-- 原子扣减库存
-- 返回：>=0 剩余库存；-1 库存未初始化；-2 库存不足
local stock = redis.call('GET', KEYS[1])
if stock == false then
    return -1
end
local qty = tonumber(ARGV[1])
local current = tonumber(stock)
if current < qty then
    return -2
end
return redis.call('DECRBY', KEYS[1], qty)
