package com.nexloko.lkl.module.hotel.controller.admin.store;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.admin.store.vo.CardLogConfigRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.store.vo.CardLogConfigSaveReqVO;
import com.nexloko.lkl.module.hotel.service.store.CardLogConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.TransactionException;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import javax.validation.constraints.Positive;

import static com.nexloko.lkl.framework.common.exception.enums.GlobalErrorCodeConstants.BAD_REQUEST;
import static com.nexloko.lkl.framework.common.exception.enums.GlobalErrorCodeConstants.INTERNAL_SERVER_ERROR;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 门店开锁日志扇区配置")
@RestController
@RequestMapping("/hotel/store/card-log-config")
@Validated
@Slf4j
public class CardLogConfigController {

    private final CardLogConfigService cardLogConfigService;

    public CardLogConfigController(CardLogConfigService cardLogConfigService) {
        this.cardLogConfigService = cardLogConfigService;
    }

    @GetMapping
    @Operation(summary = "读取门店开锁日志扇区配置")
    @PreAuthorize("@ss.hasPermission('hotel:store:query') || @ss.hasAnyRoles('super_admin', 'platform_admin', 'platform_staff')")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<CardLogConfigRespVO> get(@Positive @RequestParam("storeId") Long storeId,
                                                HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        return success(cardLogConfigService.get(storeId));
    }

    @PutMapping
    @Operation(summary = "保存门店开锁日志扇区配置")
    @PreAuthorize("@cardSectorPasswordPermission.canManageUnifiedPassword()")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Boolean> update(@Valid @RequestBody CardLogConfigSaveReqVO request) {
        cardLogConfigService.update(request);
        return success(true);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public CommonResult<?> handleInvalidConfig(MethodArgumentNotValidException exception) {
        return CommonResult.error(BAD_REQUEST.getCode(),
                exception.getBindingResult().getAllErrors().get(0).getDefaultMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public CommonResult<?> handleUnreadableConfig() {
        return CommonResult.error(BAD_REQUEST.getCode(), "开锁日志配置格式有误，请重新读取后保存");
    }

    @ExceptionHandler({DataAccessException.class, TransactionException.class})
    public CommonResult<?> handleStorageError(RuntimeException exception) {
        log.error("门店开锁日志配置访问失败，异常类型={}", exception.getClass().getSimpleName());
        return CommonResult.error(INTERNAL_SERVER_ERROR.getCode(), "门店开锁日志配置暂不可用");
    }
}
