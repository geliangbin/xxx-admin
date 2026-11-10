package com.nexloko.lkl.module.hotel.exception;

import com.nexloko.lkl.framework.common.exception.ErrorCode;
import com.nexloko.lkl.framework.common.exception.ServiceException;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

/**
 * 只属于酒店模块：为错误码业务异常保留根因堆栈，不改动全局异常框架。
 * <p>对外展示的消息由 ErrorCode 模板控制，原始 Throwable 仅放在 cause 中。</p>
 */
public final class HotelExceptionSupport {
    private HotelExceptionSupport() {
    }

    public static ServiceException exceptionWithCause(ErrorCode errorCode, Throwable cause, Object... parameters) {
        ServiceException businessException = exception(errorCode, parameters);
        if (cause != null && cause != businessException) {
            businessException.initCause(cause);
        }
        return businessException;
    }
}
