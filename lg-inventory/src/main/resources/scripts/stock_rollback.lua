-- 回滚库存，上限为活动总库存，防止重复回滚把库存放大
-- 返回：回滚后的库存；-1 库存 key 不存在
local stock = redis.call('GET', KEYS[1])
if stock == false then
    return -1
end
local qty = tonumber(ARGV[1])
local total = tonumber(ARGV[2])
local current = tonumber(stock) + qty
if current > total then
    current = total
end
redis.call('SET', KEYS[1], current)
return current
