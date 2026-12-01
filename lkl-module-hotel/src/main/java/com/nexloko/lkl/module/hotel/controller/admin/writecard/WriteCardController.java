package com.nexloko.lkl.module.hotel.controller.admin.writecard;

import cn.hutool.json.JSONObject;
import io.swagger.v3.oas.annotations.Parameters;
import org.springdoc.api.annotations.ParameterObject;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

import org.springframework.validation.annotation.Validated;
import org.springframework.security.access.prepost.PreAuthorize;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Operation;

import javax.validation.constraints.*;
import javax.validation.*;
import javax.servlet.http.*;
import java.util.*;
import java.io.IOException;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;

import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.*;

import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.writecard.WriteCardDO;
import com.nexloko.lkl.module.hotel.service.writecard.WriteCardService;
import com.nexloko.lkl.module.hotel.dal.dataobject.sectorpassword.SingleCardPasswordConfigDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.sectorpassword.CardSectorPasswordLogDO;

@Tag(name = "管理后台 - 酒店写卡器")
@RestController
@RequestMapping("/hotel/write-card")
@Validated
public class WriteCardController {

    @Resource
    private WriteCardService writeCardService;

    @Resource
    private com.nexloko.lkl.module.hotel.service.sectorpassword.CardSectorPasswordService sectorPasswordService;

    @Resource
    private com.nexloko.lkl.module.hotel.service.writecard.CardClientDiagnosticService diagnosticService;

    @PostMapping("/client-diagnostic")
    @Operation(summary = "将本地发卡器原因码转换为后台统一业务码和提示")
    public CommonResult<CardClientDiagnosticRespVO> clientDiagnostic(@Valid @RequestBody CardClientDiagnosticReqVO reqVO) {
        CardClientDiagnosticRespVO diagnostic = diagnosticService.resolve(reqVO);
        // 与其他业务异常一致使用顶层 code/msg；页面通过静默请求决定提示位置。
        return CommonResult.error(diagnostic.getCode(), diagnostic.getMessage());
    }

    @GetMapping("/sector-password")
    @Operation(summary = "读取门店默认配置或指定卡片的目标扇区密码")
    @ApiAccessLog(responseEnable = false)
    @PreAuthorize("@cardSectorPasswordPermission.canManageUnifiedPassword()")
    public CommonResult<WriteCardSectorPasswordConfigRespVO> getUnifiedSectorPassword(
            @RequestParam("storeId") @NotNull @Positive Long storeId,
            @RequestParam(value = "cardNumber", required = false)
            @Pattern(regexp = "(?i)[0-9a-f]{12}") String cardNumber, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return success(cardNumber == null ? sectorPasswordService.getUnifiedConfig(storeId)
                : sectorPasswordService.getCardConfig(storeId, cardNumber));
    }

    @PutMapping("/sector-password")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @Operation(summary = "保存指定卡片的目标扇区密码并留存修改记录")
    @PreAuthorize("@cardSectorPasswordPermission.canManageUnifiedPassword()")
    public CommonResult<Boolean> updateSectorPassword(@Valid @RequestBody WriteCardSectorPasswordReqVO reqVO) {
        sectorPasswordService.updateFromReader(reqVO);
        return success(true);
    }

    @GetMapping("/sector-password/read-context")
    @Operation(summary = "获取本卡指定扇区的候选认证密码和配置目标")
    @ApiAccessLog(responseEnable = false, sanitizeKeys = {"newPassword", "candidatePasswords"})
    @PreAuthorize("@physicalCardPasswordPermission.isGranted()")
    public CommonResult<WriteCardPasswordReadContextRespVO> getSectorPasswordReadContext(
            @RequestParam("storeId") @NotNull @Positive Long storeId,
            @RequestParam(value = "cardNumber", required = false)
            @Pattern(regexp = "(?i)[0-9a-f]{12}", message = "卡片UID必须为6字节HEX") String cardNumber,
            @RequestParam(value = "sector", defaultValue = "5") Integer sector,
            @RequestParam(value = "latestOnly", defaultValue = "false") boolean latestOnly,
            HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Pragma", "no-cache");
        return success(sectorPasswordService.readContext(storeId, cardNumber, sector, latestOnly));
    }

    @PostMapping("/sector-password/prepare")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @Operation(summary = "按数据库最新密码生成实体卡KeyA修改参数")
    @PreAuthorize("@physicalCardPasswordPermission.isGranted()")
    public CommonResult<WriteCardPasswordPrepareRespVO> prepareSectorPassword(@Valid @RequestBody WriteCardPasswordPrepareReqVO reqVO) {
        return success(sectorPasswordService.prepare(reqVO));
    }

    @PostMapping("/sector-password/result")
    @Operation(summary = "保存实体卡KeyA改密真实回执和认证读回结果")
    @PreAuthorize("@physicalCardPasswordPermission.isGranted()")
    public CommonResult<WriteCardPasswordResultRespVO> saveSectorPasswordCardResult(@Valid @RequestBody WriteCardPasswordResultReqVO reqVO) {
        return success(sectorPasswordService.recordCardResult(reqVO));
    }

    @GetMapping("/sector-password/card-config-page")
    @ApiAccessLog(responseEnable = false)
    @PreAuthorize("@cardSectorPasswordPermission.canManageUnifiedPassword()")
    public CommonResult<PageResult<SingleCardPasswordConfigDO>> getCardConfigPage(
            @Valid @ParameterObject WriteCardPasswordLogPageReqVO req, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return success(sectorPasswordService.getCardConfigPage(req));
    }

    @GetMapping("/sector-password/card-result-page")
    @ApiAccessLog(responseEnable = false)
    @PreAuthorize("@physicalCardPasswordPermission.isGranted() or @cardSectorPasswordPermission.canManageUnifiedPassword()")
    public CommonResult<PageResult<CardSectorPasswordLogDO>> getCardResultPage(
            @Valid @ParameterObject WriteCardPasswordLogPageReqVO req, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return success(sectorPasswordService.getCardResultPage(req));
    }

    @GetMapping("/sector-password/log-page")
    @Operation(summary = "分页查询门店扇区密码配置和实体卡改密历史")
    @ApiAccessLog(responseEnable = false)
    @PreAuthorize("@cardSectorPasswordPermission.canManageUnifiedPassword()")
    public CommonResult<PageResult<CardSectorPasswordLogDO>> getSectorPasswordLogPage(
            @Valid @ParameterObject WriteCardPasswordLogPageReqVO reqVO, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return success(sectorPasswordService.getLogPage(reqVO));
    }

        /**
         * 添加写卡器
         *
         * storeId 从 WriteCardAddReqVO 中获取，不要再额外传 storeId，
         * 避免出现 body 里的 storeId 和 requestParam 里的 storeId 不一致。
         */
        @PostMapping("/add/write/card")
        @Operation(summary = "添加写卡器")
        //@PreAuthorize("@ss.hasPermission('hotel:write-card:create')")
        public CommonResult<Integer> addWriteCard(@Valid @RequestBody WriteCardAddReqVO reqVO) {
            Integer result = writeCardService.addWriteCard(reqVO);
            return success(result);
        }

        /**
         * 自动同步本地发卡器信息。
         *
         * <p>房态页、入住详情页进入页面时会读取本地发卡器 MAC / 版本号。
         * 这个接口专门用于这类自动同步场景：已存在相同 MAC 时只刷新版本和更新时间，
         * 不提示“MAC 已存在”，避免把后台自动同步误当成手动新增。</p>
         */
        @PostMapping("/sync-device")
        @Operation(summary = "自动同步本地发卡器信息")
        public CommonResult<Boolean> syncWriteCardDevice(@Valid @RequestBody WriteCardAddReqVO reqVO) {
            return success(writeCardService.syncWriteCardDevice(reqVO));
        }

        /**
         * 修改写卡器
         *
         * storeId 从 WriteCardUpdateReqVO 中获取。
         * 后端修改时必须按 id + store_id 更新，不能只按 id 更新。
         */
        @PutMapping("/update")
        @Operation(summary = "修改写卡器")
       // @PreAuthorize("@ss.hasPermission('hotel:write-card:update')")
        public CommonResult<Boolean> updateWriteCard(@Valid @RequestBody WriteCardUpdateReqVO reqVO) {
            writeCardService.updateWriteCard(reqVO);
            return success(true);
        }

        /**
         * 删除写卡器
         *
         * 没有 VO，所以必须显式传 id + storeId。
         */
        @DeleteMapping("/delete")
        @Operation(summary = "删除酒店写卡器")
        @Parameters({
                @Parameter(name = "id", description = "编号", required = true, example = "1024"),
                @Parameter(name = "storeId", description = "门店 ID", required = true, example = "35")
        })
        //@PreAuthorize("@ss.hasPermission('hotel:write-card:delete')")
        public CommonResult<Boolean> deleteWriteCard(@RequestParam("id") Long id,
                                                     @RequestParam("storeId") Long storeId) {
            writeCardService.deleteWriteCard(id, storeId);
            return success(true);
        }

        /**
         * 获取写卡器详情
         *
         * 没有 VO，所以必须显式传 id + storeId。
         */
        @GetMapping("/get")
        @Operation(summary = "获得酒店写卡器")
        @Parameters({
                @Parameter(name = "id", description = "编号", required = true, example = "1024"),
                @Parameter(name = "storeId", description = "门店 ID", required = true, example = "35")
        })
        //@PreAuthorize("@ss.hasPermission('hotel:write-card:query')")
        public CommonResult<WriteCardRespVO> getWriteCard(@RequestParam("id") Long id,
                                                          @RequestParam("storeId") Long storeId) {
            WriteCardDO writeCard = writeCardService.getWriteCard(id, storeId);
            return success(BeanUtils.toBean(writeCard, WriteCardRespVO.class));
        }

        /**
         * 分页查询写卡器
         *
         * storeId 从 WriteCardPageReqVO 中获取。
         * 前端请求示例：
         * GET /admin-api/hotel/write-card/page?pageNo=1&pageSize=10&storeId=35
         */
        @GetMapping("/page")
        @Operation(summary = "获得酒店写卡器分页")
        //@PreAuthorize("@ss.hasPermission('hotel:write-card:query')")
        public CommonResult<PageResult<WriteCardRespVO>> getWriteCardPage(
                @Valid @ParameterObject WriteCardPageReqVO pageReqVO) {

            PageResult<WriteCardDO> pageResult = writeCardService.getWriteCardPage(pageReqVO);
            return success(BeanUtils.toBean(pageResult, WriteCardRespVO.class));
        }



    /**
     * 卡片分析
     *
     */
    @GetMapping("/analysis")
    @Operation(summary = "卡片分析")
    //@PreAuthorize("@ss.hasPermission('hotel:write-card:query')")
    public CommonResult<CardAnalysisRespVO> analysisCard(@Valid CardAnalysisReqVO reqVO) {
        sectorPasswordService.requireStoreAccess(reqVO.getStoreId());
        return success(writeCardService.analysisCard(reqVO));
    }

    /**
     * 制作通用卡
     * <p>
     * 兼容旧接口：
     * GET /hotel/write-card/general
     */
    @GetMapping("/general")
    @Operation(summary = "制作通用卡", description = "支持楼层卡、楼栋卡、全通卡")
    @ApiAccessLog(responseEnable = false)
   //  @PreAuthorize("@ss.hasPermission('hotel:write-card:general')")
    public CommonResult<JSONObject> generalCard(@Valid GeneralCardReqVO reqVO, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return success(writeCardService.generalCard(reqVO));
    }

    @PostMapping("/general/write-result")
    @Operation(summary = "楼层卡/楼栋卡/全通卡真实写卡结果回传")
    public CommonResult<Boolean> generalCardWriteResult(@Valid @RequestBody GeneralCardWriteResultReqVO reqVO) {
        return success(writeCardService.confirmGeneralCardWriteResult(reqVO));
    }


    /**
     * 删卡
     *
     * @param reqVO 删卡请求参数
     * @return 写卡器删卡指令
     */
    @GetMapping("/production/delete")
    @Operation(summary = "删卡")
     // @PreAuthorize("@ss.hasPermission('hotel:write-card:delete')")
    public CommonResult<JSONObject> deleteProductionCard(@Valid HCardRecordDeleteReqVO reqVO) {
        return success(writeCardService.deleteProductionCard(reqVO));
    }

    /**
     * 删卡
     * <p>
     * 说明：
     * 1. 保持旧接口语义：GET 请求；
     * 2. 参数通过 query 传入；
     * 3. Controller 不写业务逻辑；
     * 4. 统一调用 Service；
     * 5. 统一返回 CommonResult。
     */
    @GetMapping("/production/delete-room-card")
    @Operation(summary = "删卡 - 生成写卡器清卡指令")
    //@PreAuthorize("@ss.hasPermission('hotel:write-card:production')")
    public CommonResult<DeleteProductionCardRespVO> deleteProductionCard(
            @Valid @ParameterObject DeleteProductionCardReqVO reqVO) {
        return success(writeCardService.deleteProductionCard(reqVO));
    }


    /**
     * 制卡 - 普通房卡、应急卡
     *
     */
    @PostMapping("/production")
    @Operation(summary = "制卡 - 普通房卡-应急卡")
    @ApiAccessLog(responseEnable = false)
    //@PreAuthorize("@ss.hasPermission('hotel:write-card:production')")
    public CommonResult<JSONObject> productionCard(@Valid @RequestBody ProductionCardReqVO reqVO,
                                                  HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return success(writeCardService.productionCard(reqVO));
    }

    @PostMapping("/production/write-result")
    @Operation(summary = "制卡结果回传", description = "前端调用本地发卡器后，将真实写卡成功/失败结果回传后台")
    //@PreAuthorize("@ss.hasPermission('hotel:write-card:production')")
    public CommonResult<Boolean> productionCardWriteResult(@Valid @RequestBody ProductionCardWriteResultReqVO reqVO) {
        return success(writeCardService.confirmProductionCardWriteResult(reqVO));
    }

}
