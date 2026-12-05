package com.nexloko.lkl.module.hotel.controller.admin.iot;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.util.servlet.ServletUtils;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.AppIotProvisionReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.AppIotProvisionRespVO;
import com.nexloko.lkl.module.hotel.service.iot.IotProvisionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.annotation.security.PermitAll;
import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

/**
 * ESP32 免烧录 MQTT 三元组接口。
 *
 * <p>外部完整访问地址：</p>
 * <pre>POST /admin-api/iot/bootstrap/provision</pre>
 */
@Tag(name = "App - MQTT免烧录三元组")
@RestController
@RequestMapping("/iot/bootstrap")
@Validated
public class AppIotProvisionController {

    @Resource
    private IotProvisionService iotProvisionService;

    /**
     * 硬件只需要上传 device_mac，后台根据 h_device.device_mac -> h_device.model_id -> iot_product.product_key
     * 生成或返回已有三元组。
     */
    @PermitAll
    @PostMapping("/provision")
    @Operation(summary = "ESP32根据device_mac获取MQTT三元组")
    public CommonResult<AppIotProvisionRespVO> provision(@Valid @RequestBody AppIotProvisionReqVO reqVO,
                                                         HttpServletRequest request) {
        String requestIp = ServletUtils.getClientIP(request);
        return success(iotProvisionService.provisionByDeviceMac(reqVO.getDeviceMac(), requestIp));
    }

}
