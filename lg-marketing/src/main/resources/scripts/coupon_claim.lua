-- 返回：-2 已领完；>=0 剩余库存
local stock = redis.call('GET', KEYS[1])
if not stock then return -1 end
if tonumber(stock) <= 0 then return -2 end
return redis.call('DECR', KEYS[1])
