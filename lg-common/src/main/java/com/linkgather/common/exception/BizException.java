package com.linkgather.common.exception;

import com.linkgather.common.api.ResultCode;
import lombok.Getter;

/**
 * 业务异常：由全局异常处理器转换为统一响应，不打印堆栈。
 */
@Getter
public class BizException extends RuntimeException {

    private final int code;

    public BizException(ResultCode rc) {
        super(rc.getMessage());
        this.code = rc.getCode();
    }

    public BizException(ResultCode rc, String detail) {
        super(rc.getMessage() + ": " + detail);
        this.code = rc.getCode();
    }

    public BizException(ResultCode rc, Throwable cause) {
        super(rc.getMessage(), cause);
        this.code = rc.getCode();
    }
}
