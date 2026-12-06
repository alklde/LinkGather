-- 演示数据：团长 1001 + 用户 1002，两家店、两个商品、两个团购活动
-- 每个 .sql 文件是独立的 mysql 会话，必须各自声明字符集，否则中文按 latin1 存进去
SET NAMES utf8mb4;
USE linkgather;

-- 1000 是平台管理员（role=1），管理端接口仅该账号可访问
INSERT INTO t_user (id, phone, nickname, avatar, status, role) VALUES
 (1000, '13900000000', '平台管理员', NULL, 1, 1),
 (1001, '13800000001', '团长小陈', NULL, 1, 0),
 (1002, '13800000002', '邻居小林', NULL, 1, 0);

INSERT INTO t_leader (id, user_id, real_name, phone, commission_rate, status) VALUES
 (2001, 1001, '陈团长', '13800000001', 0.0500, 1);

INSERT INTO t_shop (id, leader_id, name, logo, address, longitude, latitude, status, business_status) VALUES
 (3001, 2001, '邻里鲜生（望京店）', NULL, '北京市朝阳区望京西路 8 号', 116.470000, 39.990000, 1, 1),
 (3002, 2001, '小陈果园（望京店）', NULL, '北京市朝阳区阜通东大街 6 号', 116.480000, 39.995000, 1, 1);

INSERT INTO t_category (id, shop_id, name, sort, status) VALUES
 (3101, 3001, '当季水果', 1, 1),
 (3102, 3001, '时令蔬菜', 2, 1),
 (3201, 3002, '水果礼盒', 1, 1);

INSERT INTO t_product (id, shop_id, name, category, category_id, main_image, price, description, status) VALUES
 (4001, 3001, '云南高山蓝莓 125g×4 盒', 'fruit', 3101, NULL, 39.90, '冷链直发，酸甜可口', 1),
 (4002, 3002, '烟台红富士苹果 5 斤', 'fruit', 3201, NULL, 29.90, '脆甜多汁，当季采摘', 1);

INSERT INTO t_staff (id, user_id, shop_id, name, role, status) VALUES
 (9001, 1002, 3001, '小林（核销员）', 2, 1);

INSERT INTO t_sku (id, product_id, name, price, status) VALUES
 (5001, 4001, '125g×4 盒', 39.90, 1),
 (5002, 4002, '5 斤装', 29.90, 1);

-- 活动 6001：3 人成团，24 小时后截止（相对当前时间）
INSERT INTO t_group_activity (id, shop_id, product_id, sku_id, title, group_price, origin_price,
                              target_members, total_stock, start_time, end_time, status, heat)
VALUES (6001, 3001, 4001, 5001, '蓝莓拼团 · 3 人成团', 19.90, 39.90,
        3, 100, DATE_SUB(NOW(), INTERVAL 1 HOUR), DATE_ADD(NOW(), INTERVAL 24 HOUR), 1, 0);

-- 活动 6002：2 人成团，1 小时后截止（用于演示超时解散）
INSERT INTO t_group_activity (id, shop_id, product_id, sku_id, title, group_price, origin_price,
                              target_members, total_stock, start_time, end_time, status, heat)
VALUES (6002, 3002, 4002, 5002, '红富士拼团 · 2 人成团', 15.90, 29.90,
        2, 50, DATE_SUB(NOW(), INTERVAL 2 HOUR), DATE_ADD(NOW(), INTERVAL 1 HOUR), 1, 0);

INSERT INTO t_group_instance (id, activity_id, target_members, member_count, status, deadline)
VALUES (7001, 6001, 3, 0, 0, DATE_ADD(NOW(), INTERVAL 24 HOUR)),
       (7002, 6002, 2, 0, 0, DATE_ADD(NOW(), INTERVAL 1 HOUR));

INSERT INTO t_pickup_point (id, shop_id, name, address, longitude, latitude, status) VALUES
 (8001, 3001, '望京西路自提点', '北京市朝阳区望京西路 8 号', 116.470000, 39.990000, 1),
 (8002, 3002, '阜通东大街自提点', '北京市朝阳区阜通东大街 6 号', 116.480000, 39.995000, 1);

-- 账号资料
UPDATE t_user SET bio = '住在望京，爱拼团也爱分享' WHERE id = 1001;
UPDATE t_user SET bio = '邻里鲜生店长，负责选品和售后' WHERE id = 1002;

-- 优惠券：店铺满减 + 平台折扣
INSERT INTO t_coupon (id, shop_id, title, type, threshold, amount, discount, stock, total, begin_time, end_time, status) VALUES
 (7101, 3001, '满 20 减 5', 1, 20.00, 5.00, NULL, 200, 200, DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_ADD(NOW(), INTERVAL 30 DAY), 1),
 (7102, NULL, '全场 9 折（满 50 可用）', 2, 50.00, 0.00, 0.90, 100, 100, DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_ADD(NOW(), INTERVAL 30 DAY), 1);

-- 点评社区：两条探店笔记 + 关注 + 点赞
INSERT INTO t_note (id, user_id, title, content, images, shop_id, activity_id, like_count, favorite_count, comment_count, status) VALUES
 (8101, 1001, '望京这家自提点的蓝莓真的绝', '第一次跟团买蓝莓，125g×4 盒才 19.9，果子很新鲜，自提点就在小区门口，老板娘还送了冰袋。', '', 3001, 6001, 2, 1, 1, 1),
 (8102, 1002, '团长选品笔记：红富士怎么挑', '看果形、看条纹、掂重量。我们店的 5 斤装都是当季采摘，拼团价 15.9，坏果包赔。', '', 3002, 6002, 1, 0, 0, 1);

INSERT INTO t_follow (id, user_id, follow_user_id) VALUES
 (8201, 1001, 1002),
 (8202, 1002, 1001);

INSERT INTO t_note_like (id, note_id, user_id) VALUES
 (8301, 8101, 1002),
 (8302, 8102, 1001);

INSERT INTO t_note_favorite (id, note_id, user_id) VALUES
 (8401, 8101, 1002);

INSERT INTO t_note_comment (id, note_id, user_id, content) VALUES
 (8501, 8101, 1002, '下次拼团记得喊我！');
