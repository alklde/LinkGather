package com.linkgather.common.api;

import lombok.Getter;

/**
 * 统一业务返回码。
 * <p>约定：0 成功；1xxx 通用错误；2xxx 用户/权限；3xxx 商品；4xxx 库存/活动；5xxx 交易。</p>
 */
@Getter
public enum ResultCode {

    SUCCESS(0, "ok"),

    PARAM_INVALID(1001, "参数不合法"),
    RATE_LIMITED(1002, "请求过于频繁，请稍后再试"),
    SYSTEM_ERROR(1099, "系统繁忙，请稍后再试"),

    UNAUTHORIZED(2001, "未登录或登录已过期"),
    FORBIDDEN(2002, "无权访问"),
    SMS_CODE_INVALID(2003, "验证码错误或已过期"),
    TOKEN_INVALID(2004, "令牌无效或已失效"),

    PRODUCT_NOT_FOUND(3001, "商品不存在"),
    SHOP_NOT_FOUND(3002, "店铺不存在"),
    CATEGORY_NOT_FOUND(3003, "商品分类不存在"),
    SHOP_CLOSED(3004, "店铺休息中，暂不接单"),

    ACTIVITY_NOT_FOUND(4001, "团购活动不存在"),
    ACTIVITY_NOT_STARTED(4002, "活动尚未开始"),
    ACTIVITY_ENDED(4003, "活动已结束"),
    ACTIVITY_CLOSED(4004, "活动已停止成团"),
    STOCK_NOT_ENOUGH(4005, "库存不足"),
    STOCK_NOT_INITIALIZED(4006, "库存未初始化"),
    GROUP_NOT_FOUND(4007, "拼团不存在"),
    GROUP_DISSOLVED(4008, "拼团已解散"),

    ORDER_NOT_FOUND(5001, "订单不存在"),
    ORDER_STATUS_ILLEGAL(5002, "订单状态不允许该操作"),
    ORDER_ALREADY_PAID(5003, "订单已支付"),
    ORDER_ALREADY_VERIFIED(5004, "订单已核销"),
    VERIFY_CODE_INVALID(5005, "核销码无效或已使用"),
    PAY_CALLBACK_SIGN_INVALID(5006, "支付回调验签失败"),
    DUPLICATE_REQUEST(5007, "重复请求"),
    REFUND_NOT_FOUND(5008, "退款单不存在"),
    CART_EMPTY(5009, "购物车没有勾选的商品"),
    CART_ITEM_NOT_FOUND(5010, "购物车商品不存在"),
    REVIEW_NOT_FOUND(5011, "评价不存在"),
    REVIEW_DUPLICATE(5012, "该订单已评价"),
    STAFF_NOT_FOUND(2005, "员工不存在"),
    COUPON_NOT_FOUND(4010, "优惠券不存在"),
    COUPON_SOLD_OUT(4011, "优惠券已领完"),
    COUPON_NOT_AVAILABLE(4012, "优惠券不在有效期内"),
    COUPON_ALREADY_CLAIMED(4013, "已经领过这张券"),
    COUPON_THRESHOLD_NOT_REACHED(4014, "订单金额未达到优惠券门槛"),
    ADDRESS_NOT_FOUND(5013, "地址不存在"),
    NOTE_NOT_FOUND(5014, "笔记不存在"),
    FOLLOW_SELF(5015, "不能关注自己"),
    UPLOAD_FAILED(1003, "文件上传失败");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
