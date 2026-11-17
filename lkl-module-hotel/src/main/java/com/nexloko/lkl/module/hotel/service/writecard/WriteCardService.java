package com.nexloko.lkl.module.hotel.service.writecard;

import java.util.*;
import javax.validation.*;

import cn.hutool.json.JSONObject;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.writecard.WriteCardDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;

/**
 * 酒店写卡器 Service 接口
 *
 * @author 耐克斯
 */
public interface WriteCardService {



    /**
     * 删除酒店写卡器
     *
     * @param id 写卡器 ID
     * @param storeId 门店 ID
     */
    void deleteWriteCard(Long id, Long storeId);

    /**
     * 修改写卡器
     *
     * @param updateReqVO 修改请求
     */
    void updateWriteCard(WriteCardUpdateReqVO updateReqVO);

    /**
     * 获得酒店写卡器
     *
     * @param id 写卡器 ID
     * @param storeId 门店 ID
     * @return 写卡器
     */
    WriteCardDO getWriteCard(Long id, Long storeId);


    /**
     * 创建酒店写卡器
     *
     * @param createReqVO 创建请求
     * @return 编号
     */
    Long createWriteCard(@Valid WriteCardCreateReqVO createReqVO);



    /**
     * 删除酒店写卡器
     *
     * @param id 编号
     */
    void deleteWriteCard(Long id);

    /**
     * 获得酒店写卡器
     *
     * @param id 编号
     * @return 酒店写卡器
     */
    WriteCardDO getWriteCard(Long id);

    /**
     * 获得酒店写卡器分页
     *
     * @param pageReqVO 分页请求
     * @return 分页结果
     */
    PageResult<WriteCardDO> getWriteCardPage(WriteCardPageReqVO pageReqVO);

    /**
     * 根据发卡器 MAC 刷新更新时间
     *
     * @param deviceMac 发卡器 MAC
     */
    void refreshWriteCardTime(String deviceMac);

    /**
     * 卡片分析
     *
     * @param reqVO 请求参数
     * @return 分析结果
     */
    CardAnalysisRespVO analysisCard(@Valid CardAnalysisReqVO reqVO);


    /**
     * 制作通用卡
     *
     * 包含：
     * 1. 楼层卡
     * 2. 楼栋卡
     * 3. 全通卡
     *
     * @param reqVO 请求参数
     * @return 写卡器需要的 JSON 数据
     */
    JSONObject generalCard(GeneralCardReqVO reqVO);

    /** 物理写卡确认：只有本地发卡器确实成功后，流水才可生效。 */
    Boolean confirmGeneralCardWriteResult(GeneralCardWriteResultReqVO reqVO);


    /**
     * 删卡
     *
     * 原逻辑：
     * 1. 根据卡号查询最新一条制卡记录；
     * 2. 如果记录存在，把该记录状态改为 3，也就是已失效；
     * 3. 生成写卡器删卡指令；
     * 4. 返回给前端，由前端调用本地写卡器写入卡片。
     *
     * @param reqVO 删卡请求参数
     * @return 写卡器删卡指令 JSON
     */
    JSONObject deleteProductionCard(HCardRecordDeleteReqVO reqVO);



    /**
     * 添加写卡器
     *
     * 全局唯一逻辑：
     *
     * 1. 必须携带 storeId
     * 2. deviceMac 全局不能重复
     * 3. 根据 deviceMac 全局查询 h_write_card
     * 4. 不存在：新增，并绑定当前 storeId
     * 5. 已存在且属于当前 storeId：只更新 updateTime
     * 6. 已存在但属于其它 storeId：禁止添加，抛出异常
     * 7. 如果根据 deviceMac 查出多条：说明存在脏数据，要求先清理
     *
     * @param reqVO 添加写卡器请求参数
     * @return 新增时返回 insert 结果；已存在且属于当前门店时返回 null
     */
    Integer addWriteCard(WriteCardAddReqVO reqVO);

    /**
     * 自动同步本地发卡器设备信息。
     *
     * <p>这个方法给房态页 / 入住详情页初始化发卡器时使用，必须是幂等逻辑：
     * 已存在相同 MAC 时只刷新版本号和更新时间，不把后台自动同步当成一次“新增发卡器”操作。</p>
     *
     * @param reqVO 本地发卡器信息
     * @return 是否处理成功
     */
    Boolean syncWriteCardDevice(WriteCardAddReqVO reqVO);



    /**
     * 制卡 - 普通房卡
     */
    JSONObject productionCard(ProductionCardReqVO reqVO);

    /** PC-specific single-room issuance, separate from the legacy shared entry. */
    JSONObject productionCardForPc(ProductionCardReqVO reqVO);


    /**
     * 回传本地发卡器真实写卡结果。
     *
     * <p>/production 只负责生成写卡指令；该方法由前端在本地写卡器返回后调用，
     * 用于把待确认记录改为“生效中”或“制卡失败”。</p>
     */
    Boolean confirmProductionCardWriteResult(ProductionCardWriteResultReqVO reqVO);


    /**
     * 删卡
     *
     * 业务逻辑：
     * 1. 根据卡号查询最新卡记录；
     * 2. 如果存在，则把该记录状态改成 3 = 已失效；
     * 3. 返回写卡器清卡指令；
     * 4. 不新增卡记录，保持旧逻辑不变。
     *
     * @param reqVO 请求参数
     * @return 写卡器清卡指令
     */
    DeleteProductionCardRespVO deleteProductionCard(DeleteProductionCardReqVO reqVO);
}