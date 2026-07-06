package com.nexloko.lkl.module.hotel.controller.admin.chatquickimage;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.chatquickimage.vo.ChatQuickImageListReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.chatquickimage.vo.ChatQuickImageRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.chatquickimage.vo.ChatQuickImageSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.chatquickimage.ChatQuickImageDO;
import com.nexloko.lkl.module.hotel.service.chatquickimage.ChatQuickImageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.validation.Valid;
import javax.validation.constraints.NotNull;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 酒店客服快捷图片")
@RestController
@RequestMapping("/hotel/chat-quick-image")
@Validated
public class ChatQuickImageController {

    @Resource
    private ChatQuickImageService chatQuickImageService;

    @PostMapping("/create")
    @Operation(summary = "创建快捷图片")
    public CommonResult<Long> createQuickImage(@Valid @RequestBody ChatQuickImageSaveReqVO reqVO) {
        return success(chatQuickImageService.createQuickImage(reqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新快捷图片")
    public CommonResult<Boolean> updateQuickImage(@Valid @RequestBody ChatQuickImageSaveReqVO reqVO) {
        chatQuickImageService.updateQuickImage(reqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除快捷图片")
    @Parameter(name = "id", description = "快捷图片 ID", required = true)
    @Parameter(name = "storeId", description = "门店 ID", required = true)
    public CommonResult<Boolean> deleteQuickImage(
            @RequestParam("id") @NotNull(message = "快捷图片ID不能为空") Long id,
            @RequestParam("storeId") @NotNull(message = "门店ID不能为空") Long storeId) {
        chatQuickImageService.deleteQuickImage(id, storeId);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获取快捷图片详情")
    public CommonResult<ChatQuickImageRespVO> getQuickImage(
            @RequestParam("id") @NotNull(message = "快捷图片ID不能为空") Long id,
            @RequestParam("storeId") @NotNull(message = "门店ID不能为空") Long storeId) {
        ChatQuickImageDO image = chatQuickImageService.getQuickImage(id, storeId);
        return success(BeanUtils.toBean(image, ChatQuickImageRespVO.class));
    }

    @GetMapping("/list")
    @Operation(summary = "获取当前酒店快捷图片列表")
    public CommonResult<List<ChatQuickImageRespVO>> getQuickImageList(@Valid ChatQuickImageListReqVO reqVO) {
        List<ChatQuickImageDO> list = chatQuickImageService.getQuickImageList(reqVO);
        return success(BeanUtils.toBean(list, ChatQuickImageRespVO.class));
    }
}
